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
import com.avshishi.app.voice.VoiceOption
import com.avshishi.core.backup.BackupException
import com.avshishi.core.lang.Lang
import kotlinx.coroutines.CancellationException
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
        fun backendLabel(b: LocalBackend) = when (b) {
            LocalBackend.AUTO -> "אוטומטי"
            LocalBackend.GPU -> "GPU"
            LocalBackend.CPU -> "מעבד (CPU)"
        }
    }
}
