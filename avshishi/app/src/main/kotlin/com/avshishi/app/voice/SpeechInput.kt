package com.avshishi.app.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.avshishi.core.lang.Lang
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class SttProblem {
    /** No on-device recognizer and the user has not decided about Google's online service. */
    NEEDS_NETWORK_CONSENT,
    /** The on-device recognizer has no language pack for this language. */
    LANGUAGE_PACK_MISSING,
    NO_PERMISSION,
    NO_RECOGNIZER,
    NOTHING_HEARD,
    OTHER,
}

sealed interface SttState {
    data object Idle : SttState
    data class Listening(val partial: String, val onDevice: Boolean) : SttState
    data class Final(val text: String, val onDevice: Boolean) : SttState
    data class Error(val problem: SttProblem) : SttState
}

/**
 * Android speech recognition, on the device whenever possible. Google's online service is used
 * only if the user allowed it (blueprint: local-first, approval before data leaves the phone).
 * Must be called from the main thread.
 */
class SpeechInput(
    private val context: Context,
    private val arbiter: MicArbiter? = null,
    private val user: MicUser = MicUser.CHAT,
) {
    private var recognizer: SpeechRecognizer? = null
    private var usingOnDevice = false
    private var lastLang: Lang = Lang.HE
    private var allowNetwork = false
    private var triedFallback = false

    private val _state = MutableStateFlow<SttState>(SttState.Idle)
    val state: StateFlow<SttState> = _state

    private fun set(v: SttState) {
        _state.value = v
        arbiter?.set(user, v is SttState.Listening)
    }

    val onDeviceAvailable: Boolean get() = SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    fun start(lang: Lang, allowNetwork: Boolean?) {
        stop()
        lastLang = lang
        this.allowNetwork = allowNetwork == true
        triedFallback = false
        when {
            onDeviceAvailable -> begin(onDevice = true)
            allowNetwork == true && SpeechRecognizer.isRecognitionAvailable(context) -> begin(onDevice = false)
            allowNetwork == null -> set(SttState.Error(SttProblem.NEEDS_NETWORK_CONSENT))
            !SpeechRecognizer.isRecognitionAvailable(context) -> set(SttState.Error(SttProblem.NO_RECOGNIZER))
            else -> set(SttState.Error(SttProblem.LANGUAGE_PACK_MISSING))
        }
    }

    private fun intent(lang: Lang) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang.bcp47)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, !allowNetwork)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        if (Build.VERSION.SDK_INT >= 34) {
            putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
            putStringArrayListExtra(
                RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,
                arrayListOf(Lang.HE.bcp47, Lang.EN.bcp47, Lang.FR.bcp47),
            )
        }
    }

    private fun begin(onDevice: Boolean) {
        usingOnDevice = onDevice
        val r = if (onDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(listener)
        set(SttState.Listening("", onDevice))
        r.startListening(intent(lastLang))
    }

    /** Asks the on-device recognizer to download the language pack (Android 13+). */
    fun downloadLanguagePack(lang: Lang): Boolean {
        if (Build.VERSION.SDK_INT < 33 || !onDeviceAvailable) return false
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        return runCatching { r.triggerModelDownload(intent(lang)); true }.getOrDefault(false).also { r.destroy() }
    }

    fun stop() {
        recognizer?.run { runCatching { cancel() }; destroy() }
        recognizer = null
        if (_state.value is SttState.Listening) set(SttState.Idle)
    }

    fun reset() { set(SttState.Idle) }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onEvent(eventType: Int, params: Bundle?) {}

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            set(SttState.Listening(text, usingOnDevice))
        }

        override fun onResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            set(if (text.isBlank()) SttState.Error(SttProblem.NOTHING_HEARD) else SttState.Final(text, usingOnDevice))
            recognizer?.destroy()
            recognizer = null
        }

        override fun onError(error: Int) {
            recognizer?.destroy()
            recognizer = null
            val languageProblem = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
            if (languageProblem && usingOnDevice && allowNetwork && !triedFallback && SpeechRecognizer.isRecognitionAvailable(context)) {
                triedFallback = true
                begin(onDevice = false)
                return
            }
            val problem = when {
                languageProblem && !allowNetwork -> SttProblem.LANGUAGE_PACK_MISSING
                error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SttProblem.NO_PERMISSION
                error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SttProblem.NOTHING_HEARD
                else -> SttProblem.OTHER
            }
            set(SttState.Error(problem))
        }
    }
}
