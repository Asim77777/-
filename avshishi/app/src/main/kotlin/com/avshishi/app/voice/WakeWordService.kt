package com.avshishi.app.voice

import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.avshishi.app.AppContainer
import com.avshishi.app.AvshishiApp
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.Executor

sealed interface WakeStatus {
    data object Off : WakeStatus
    data object Starting : WakeStatus
    data object Listening : WakeStatus
    data class Paused(val byUser: Boolean, val users: Set<MicUser>) : WakeStatus
    data object Answering : WakeStatus
    data class Unavailable(val reason: WakeUnavailable) : WakeStatus
    /** Android refused to start the microphone service from the background: one tap on the notification fixes it. */
    data object NeedsTap : WakeStatus
    data object NoPermission : WakeStatus
}

/**
 * Listens for "אבשישי" while the app is closed: a foreground service of type microphone with a
 * permanent notification (Android requires it, and the green microphone dot stays on). The audio
 * is examined in memory, 100 ms at a time, and never stored or sent.
 */
class WakeWordService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var c: AppContainer
    private var loop: Job? = null
    private val userPaused = MutableStateFlow(false)
    private var modeListener: AudioManager.OnModeChangedListener? = null
    @Volatile private var lastText = ""

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        c = (application as AvshishiApp).container()
        watchCalls()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TURN_OFF -> {
                scope.launch {
                    c.settingsRepo.update { it.copy(wakeWordEnabled = false) }
                    c.audit.log(AuditType.VOICE, "מילת ההפעלה כובתה מההתראה", AuditOutcome.APPROVED)
                }
                stopListening()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> userPaused.value = true
            ACTION_RESUME -> userPaused.value = false
        }
        if (!goForeground()) {
            stopListening()
            return START_NOT_STICKY
        }
        if (loop?.isActive != true) loop = scope.launch { listenLoop() }
        return START_STICKY
    }

    private fun goForeground(): Boolean {
        if (!AudioCapture.permitted(this)) {
            _status.value = WakeStatus.NoPermission
            return false
        }
        return try {
            ServiceCompat.startForeground(
                this, WakeNotifications.ID_ONGOING,
                WakeNotifications.ongoing(this, lastText.ifEmpty { "מתחיל להקשיב…" }, userPaused.value),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
            WakeNotifications.cancelTapToStart(this)
            true
        } catch (e: Exception) {
            // ForegroundServiceStartNotAllowedException or SecurityException: started from the
            // background (after a restart or by the system), where Android forbids the microphone.
            Log.w(TAG, "cannot start in the foreground", e)
            _status.value = WakeStatus.NeedsTap
            WakeNotifications.showTapToStart(this, "אנדרואיד עצר את ההאזנה למילה \"אבשישי\". הקשה אחת מפעילה אותה שוב.")
            false
        }
    }

    private fun stopListening() {
        loop?.cancel()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private suspend fun listenLoop() {
        _status.value = WakeStatus.Starting
        val engine = KeywordSpotterEngine(this)
        var detector: KeywordSpotterEngine.Detector? = null
        var detectorKey: Pair<List<String>, Float>? = null
        try {
            while (scope.isActive) {
                val s = c.settings.value
                if (s == null) { delay(200); continue }
                if (!s.wakeWordEnabled) break

                // Step aside while someone else needs the microphone or the speaker.
                val busy = c.arbiter.busy.value
                if (busy.isNotEmpty() || userPaused.value) {
                    show(WakeStatus.Paused(userPaused.value, busy))
                    combine(c.arbiter.busy, userPaused) { b, p -> b.isEmpty() && !p }.first { it }
                    detector?.restart()
                    continue
                }

                val key = s.wakeSpellings to s.wakeThreshold
                if (detector == null || key != detectorKey) {
                    detector?.close()
                    detector = null
                    detector = try {
                        engine.detector(s.wakeSpellings, s.wakeThreshold)
                    } catch (e: WakeEngineException) {
                        Log.e(TAG, "wake engine unavailable: ${e.reason}", e.cause)
                        show(WakeStatus.Unavailable(e.reason))
                        break
                    }
                    detectorKey = key
                }

                if (!AudioCapture.permitted(this)) {
                    show(WakeStatus.NoPermission)
                    break
                }
                val heard = listenOnce(detector, key)
                if (heard) {
                    show(WakeStatus.Answering)
                    _lastDetection.value = System.currentTimeMillis()
                    val locked = getSystemService<KeyguardManager>()?.isDeviceLocked ?: true
                    runCatching { VoiceSession(this, c).run(locked) }
                        .onFailure { Log.e(TAG, "voice session failed", it) }
                    detector.restart()
                }
            }
        } finally {
            detector?.close()
            if (_status.value !is WakeStatus.Unavailable && _status.value !is WakeStatus.NoPermission) _status.value = WakeStatus.Off
            // Turned off, unavailable or no permission: no notification is left behind.
            stopListening()
        }
    }

    /**
     * Reads the microphone until the word is heard (true), or until it must stop: someone else
     * needs the microphone, the user paused, or the settings changed (false).
     */
    private suspend fun listenOnce(detector: KeywordSpotterEngine.Detector, key: Pair<List<String>, Float>): Boolean {
        val cap = AudioCapture.open(this)
        if (cap == null) {
            // Another app holds the microphone (a call, a recorder): try again shortly.
            show(WakeStatus.Paused(false, emptySet()))
            delay(3_000)
            return false
        }
        show(WakeStatus.Listening)
        cap.use {
            while (scope.isActive) {
                if (c.arbiter.busy.value.isNotEmpty() || userPaused.value) return false
                val s = c.settings.value ?: return false
                if (!s.wakeWordEnabled || (s.wakeSpellings to s.wakeThreshold) != key) return false
                val chunk = it.read() ?: return false
                if (detector.feed(chunk) != null) return true
            }
        }
        return false
    }

    private fun show(st: WakeStatus) {
        _status.value = st
        val text = when (st) {
            WakeStatus.Listening -> "מקשיב למילה \"אבשישי\". השמע לא נשמר ולא נשלח."
            is WakeStatus.Paused -> when {
                st.byUser -> "מושהה. לחץ \"המשך להקשיב\" כדי לחזור."
                MicUser.CALL in st.users -> "מושהה בזמן שיחה."
                st.users.isEmpty() -> "המיקרופון תפוס באפליקציה אחרת. אנסה שוב בעוד רגע."
                else -> "מושהה בזמן שאבשישי מדבר או מקשיב בתוך האפליקציה."
            }
            WakeStatus.Answering -> "שומע אותך…"
            is WakeStatus.Unavailable -> "מילת ההפעלה לא זמינה בגרסה הזו."
            else -> return
        }
        if (text != lastText) {
            lastText = text
            WakeNotifications.update(this, text, userPaused.value)
        }
    }

    /** Phone and VoIP calls pause the listener. */
    private fun watchCalls() {
        val am = getSystemService<AudioManager>() ?: return
        fun inCall(mode: Int) = mode == AudioManager.MODE_IN_CALL || mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE || mode == AudioManager.MODE_CALL_SCREENING
        c.arbiter.set(MicUser.CALL, inCall(am.mode))
        val l = AudioManager.OnModeChangedListener { mode -> c.arbiter.set(MicUser.CALL, inCall(mode)) }
        val direct = Executor { it.run() }
        runCatching { am.addOnModeChangedListener(direct, l) }.onSuccess { modeListener = l }
    }

    override fun onDestroy() {
        modeListener?.let { l -> runCatching { getSystemService<AudioManager>()?.removeOnModeChangedListener(l) } }
        c.arbiter.set(MicUser.CALL, false)
        scope.cancel()
        if (_status.value !is WakeStatus.Unavailable && _status.value !is WakeStatus.NeedsTap) _status.value = WakeStatus.Off
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AvshishiWake"
        const val ACTION_PAUSE = "com.avshishi.assistant.wake.PAUSE"
        const val ACTION_RESUME = "com.avshishi.assistant.wake.RESUME"
        const val ACTION_TURN_OFF = "com.avshishi.assistant.wake.OFF"

        private val _status = MutableStateFlow<WakeStatus>(WakeStatus.Off)
        val status: StateFlow<WakeStatus> = _status.asStateFlow()

        private val _lastDetection = MutableStateFlow<Long?>(null)
        /** When the word was last heard, for the live test in the settings screen. */
        val lastDetection: StateFlow<Long?> = _lastDetection.asStateFlow()

        /** Starts listening. Call while an activity of the app is visible: Android allows the microphone then. */
        fun start(context: Context) {
            if (!AudioCapture.permitted(context)) {
                _status.value = WakeStatus.NoPermission
                return
            }
            runCatching { ContextCompat.startForegroundService(context, Intent(context, WakeWordService::class.java)) }
                .onFailure { Log.w(TAG, "start refused", it) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, WakeWordService::class.java))
            _status.value = WakeStatus.Off
        }
    }
}
