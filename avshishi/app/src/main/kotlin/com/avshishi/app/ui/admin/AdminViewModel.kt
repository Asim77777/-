package com.avshishi.app.ui.admin

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avshishi.app.AppContainer
import com.avshishi.app.ai.GeminiClient
import com.avshishi.app.ai.ModelSpec
import com.avshishi.app.data.AppSettings
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.LocalBackend
import android.content.Context
import com.avshishi.app.voice.AudioCapture
import com.avshishi.app.voice.KeywordSpotterEngine
import com.avshishi.app.voice.MicUser
import com.avshishi.app.voice.VoiceOption
import com.avshishi.app.voice.WakeEngineException
import com.avshishi.app.voice.WakeUnavailable
import com.avshishi.app.voice.WakeWordService
import com.avshishi.core.backup.BackupException
import com.avshishi.core.lang.Lang
import com.avshishi.core.wake.CalibrationOutcome
import com.avshishi.core.wake.CalibrationProblem
import com.avshishi.core.wake.WakeKeywords
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The control center. Every change the user makes here is logged. */
class AdminViewModel(private val c: AppContainer) : ViewModel() {
    val settings = c.settings
    val download = c.models.state
    val verifyProgress = c.models.verifyProgress
    val engine = c.localLlm.state
    val online = c.connectivity.online
    val speakerReady = c.speaker.ready
    val audit = c.audit.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    /** A one-off result to show the user (a dialog), or null. */
    val message: StateFlow<String?> = _message.asStateFlow()
    fun clearMessage() { _message.value = null }

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _cloudKeySet = MutableStateFlow(c.cloudConfigured)
    val cloudKeySet: StateFlow<Boolean> = _cloudKeySet.asStateFlow()

    private val _geminiModels = MutableStateFlow<List<String>>(emptyList())
    val geminiModels: StateFlow<List<String>> = _geminiModels.asStateFlow()

    fun update(description: String?, transform: (AppSettings) -> AppSettings) = viewModelScope.launch {
        c.settingsRepo.update(transform)
        if (description != null) c.audit.log(AuditType.SETTINGS, description, AuditOutcome.APPROVED)
    }

    // --- Local model ---
    fun downloadModel(spec: ModelSpec) = c.models.download(spec)
    fun cancelDownload() = c.models.cancel()
    fun deleteModel(spec: ModelSpec) = c.models.delete(spec)
    val gpuCrashedBefore: Boolean get() = c.localLlm.gpuCrashedBefore

    fun setBackend(b: LocalBackend) {
        c.localLlm.unload()
        update("מנוע הרצה מקומי: ${backendLabel(b)}") { it.copy(localBackend = b) }
    }

    fun resetGpu() {
        c.localLlm.resetGpuCrashFlag()
        c.localLlm.unload()
        _message.value = "בפעם הבאה אבשישי ינסה שוב להריץ את המודל על ה-GPU."
    }

    fun testLocal() = viewModelScope.launch {
        _busy.value = true
        try {
            c.localLlm.warmUp()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            _message.value = "טעינת המודל נכשלה: ${e.message ?: e.javaClass.simpleName}"
        } finally {
            _busy.value = false
        }
    }

    // --- Cloud ---
    fun saveGeminiKey(key: String) = viewModelScope.launch {
        c.secure.geminiApiKey = key
        _cloudKeySet.value = c.cloudConfigured
        c.audit.log(AuditType.SECURITY, "מפתח Gemini נשמר (מוצפן בטלפון)", AuditOutcome.APPROVED)
        if (_cloudKeySet.value) loadGeminiModels()
    }

    fun removeGeminiKey() = viewModelScope.launch {
        c.secure.geminiApiKey = null
        _cloudKeySet.value = false
        _geminiModels.value = emptyList()
        c.audit.log(AuditType.SECURITY, "מפתח Gemini נמחק", AuditOutcome.APPROVED)
    }

    /** Sends only the key to Google, to list the models; no personal data. */
    fun loadGeminiModels() = viewModelScope.launch {
        _busy.value = true
        try {
            val list = c.gemini.listModels()
            _geminiModels.value = list
            if (c.settings.value?.geminiModel.isNullOrBlank() && list.isNotEmpty()) {
                c.settingsRepo.update { it.copy(geminiModel = GeminiClient.pickDefault(list)) }
            }
            c.audit.log(AuditType.CLOUD, "בדיקת מפתח ורשימת מודלים מ-Google (בלי מידע אישי)", AuditOutcome.INFO)
            _message.value = "המפתח תקין. נמצאו ${list.size} מודלים."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            c.audit.log(AuditType.CLOUD, "בדיקת מפתח Gemini נכשלה", AuditOutcome.FAILED)
            _message.value = "הבדיקה נכשלה: ${e.message ?: "אין חיבור"}"
        } finally {
            _busy.value = false
        }
    }

    // --- Voice ---
    fun voices(): List<VoiceOption> = c.speaker.voices()
    fun preview(name: String, lang: Lang) = c.speaker.preview(name, lang)
    fun previewDefault(lang: Lang) = c.speaker.speak(
        when (lang) {
            Lang.HE -> "שלום, אני אבשישי. המערכות מוכנות."
            Lang.EN -> "Hello, I am Avshishi. All systems are ready."
            Lang.FR -> "Bonjour, je suis Avshishi. Tous les systèmes sont prêts."
        },
    )
    fun stopSpeaking() = c.speaker.stop()
    val sttOnDevice: Boolean get() = c.speech.onDeviceAvailable

    fun downloadLanguagePack(lang: Lang) {
        _message.value = if (c.speech.downloadLanguagePack(lang)) "התבקשה הורדה של חבילת הדיבור. אנדרואיד יוריד אותה ברקע."
        else "הטלפון לא מאפשר להוריד חבילה מכאן. אפשר להוריד ידנית בהגדרות הטלפון (ראה הוראות למטה)."
        viewModelScope.launch { c.audit.log(AuditType.VOICE, "בקשת הורדת חבילת זיהוי דיבור: ${lang.bcp47}", AuditOutcome.APPROVED) }
    }

    // --- Wake word ---
    val wakeStatus = WakeWordService.status
    val wakeLastHeard = WakeWordService.lastDetection
    val wakeIncluded: Boolean by lazy { KeywordSpotterEngine(c.appContext).included }

    fun setWakeWord(enabled: Boolean, context: Context) {
        update("מילת הפעלה \"אבשישי\": ${if (enabled) "פעילה" else "כבויה"}") { it.copy(wakeWordEnabled = enabled) }
        if (enabled) WakeWordService.start(context) else WakeWordService.stop(context)
    }

    fun setWakeLevel(level: Int) =
        update("רגישות מילת ההפעלה: $level מתוך ${WakeKeywords.LEVELS}") { it.copy(wakeThreshold = WakeKeywords.thresholdFor(level)) }

    fun resetWakeCalibration() = update("כיול מילת ההפעלה אופס לברירת המחדל") {
        it.copy(wakeSpellings = emptyList(), wakeThreshold = WakeKeywords.DEFAULT_THRESHOLD, wakeCalibrated = false)
    }

    private val _calibration = MutableStateFlow<CalibrationUi>(CalibrationUi.Idle)
    val calibration: StateFlow<CalibrationUi> = _calibration.asStateFlow()
    private var calibrationJob: Job? = null

    /**
     * Four recordings of "אבשישי" and ten seconds of ordinary speech, examined on the phone and
     * then dropped: only the chosen spellings and sensitivity are kept.
     */
    fun startCalibration() {
        if (calibrationJob?.isActive == true) return
        calibrationJob = viewModelScope.launch {
            val ctx = c.appContext
            c.speaker.stop()
            c.arbiter.set(MicUser.CALIBRATION, true)
            try {
                delay(400) // the wake-word service lets go of the microphone
                val clips = mutableListOf<FloatArray>()
                for (i in 1..WAKE_CLIPS) {
                    _calibration.value = CalibrationUi.GetReady(i)
                    delay(1_200)
                    _calibration.value = CalibrationUi.SayWord(i)
                    clips += AudioCapture.recordFor(ctx, 2.5f) ?: return@launch fail("המיקרופון לא זמין. בדוק את ההרשאה ושאין שיחה פעילה.")
                }
                _calibration.value = CalibrationUi.SpeakNormally
                val speech = AudioCapture.recordFor(ctx, 10f) ?: return@launch fail("המיקרופון לא זמין.")
                _calibration.value = CalibrationUi.Analyzing
                val outcome = withContext(Dispatchers.Default) { KeywordSpotterEngine(ctx).calibrate(clips, speech) }
                clips.clear()
                when (outcome) {
                    is CalibrationOutcome.Chosen -> {
                        c.settingsRepo.update {
                            it.copy(wakeSpellings = outcome.spellings, wakeThreshold = outcome.threshold, wakeCalibrated = true)
                        }
                        c.audit.log(
                            AuditType.VOICE,
                            "כיול מילת ההפעלה: ${outcome.caught} מתוך ${outcome.of}, רגישות ${WakeKeywords.levelFor(outcome.threshold)}",
                            AuditOutcome.APPROVED,
                        )
                        _calibration.value = CalibrationUi.Done(outcome.caught, outcome.of, WakeKeywords.levelFor(outcome.threshold))
                    }
                    is CalibrationOutcome.Failed -> fail(
                        when (outcome.problem) {
                            CalibrationProblem.NOT_DETECTED ->
                                "המנוע לא זיהה את \"אבשישי\" מספיק פעמים בקול שלך. נסה שוב במקום שקט, ואמור את המילה ברור ובקצב רגיל. ההגדרות הקודמות נשארו."
                            CalibrationProblem.FALSE_ALARMS ->
                                "המנוע זיהה את המילה גם בדיבור רגיל, בלי שאמרת אותה. ההגדרות הקודמות נשארו. אפשר לנסות שוב או להוריד את הרגישות."
                        },
                    )
                }
            } catch (e: WakeEngineException) {
                fail(
                    when (e.reason) {
                        WakeUnavailable.NOT_INCLUDED -> "בגרסה הזו אין את רכיב מילת ההפעלה."
                        WakeUnavailable.NATIVE_FAILED -> "רכיב מילת ההפעלה לא נטען בטלפון הזה."
                        WakeUnavailable.NO_SPELLINGS -> "תקלה במודל מילת ההפעלה."
                    },
                )
            } finally {
                c.arbiter.set(MicUser.CALIBRATION, false)
            }
        }
    }

    private fun fail(text: String) { _calibration.value = CalibrationUi.Failed(text) }

    fun closeCalibration() {
        calibrationJob?.cancel()
        _calibration.value = CalibrationUi.Idle
    }

    // --- Backup ---
    fun export(uri: Uri, password: CharArray) = viewModelScope.launch {
        _busy.value = true
        try {
            c.backup.export(uri, password)
            _message.value = "הגיבוי המוצפן נשמר. שמור את הסיסמה במקום בטוח: בלעדיה אי אפשר לשחזר."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            c.audit.log(AuditType.BACKUP, "שמירת גיבוי נכשלה", AuditOutcome.FAILED)
            _message.value = "שמירת הגיבוי נכשלה: ${e.message}"
        } finally {
            password.fill(' ')
            _busy.value = false
        }
    }

    fun import(uri: Uri, password: CharArray) = viewModelScope.launch {
        _busy.value = true
        try {
            c.backup.import(uri, password)
            _message.value = "השחזור הושלם. הזיכרונות, המשימות וההגדרות הוחזרו, והתזכורות תוזמנו מחדש."
        } catch (e: CancellationException) {
            throw e
        } catch (e: BackupException.WrongPassword) {
            _message.value = "הסיסמה שגויה, או שהקובץ פגום. לא שוחזר דבר."
        } catch (e: BackupException.NotABackup) {
            _message.value = "הקובץ שנבחר אינו גיבוי של אבשישי. לא שוחזר דבר."
        } catch (e: Throwable) {
            c.audit.log(AuditType.BACKUP, "שחזור נכשל", AuditOutcome.FAILED)
            _message.value = "השחזור נכשל: ${e.message}. לא שוחזר דבר."
        } finally {
            password.fill(' ')
            _busy.value = false
        }
    }

    fun logSecurity(text: String) = viewModelScope.launch { c.audit.log(AuditType.SECURITY, text, AuditOutcome.APPROVED) }

    companion object {
        const val WAKE_CLIPS = 4

        fun backendLabel(b: LocalBackend) = when (b) {
            LocalBackend.AUTO -> "אוטומטי"
            LocalBackend.GPU -> "GPU"
            LocalBackend.CPU -> "מעבד (CPU)"
        }
    }
}

sealed interface CalibrationUi {
    data object Idle : CalibrationUi
    data class GetReady(val n: Int) : CalibrationUi
    data class SayWord(val n: Int) : CalibrationUi
    data object SpeakNormally : CalibrationUi
    data object Analyzing : CalibrationUi
    data class Done(val caught: Int, val of: Int, val level: Int) : CalibrationUi
    data class Failed(val text: String) : CalibrationUi
}
