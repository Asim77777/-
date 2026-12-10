package com.avshishi.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.avshishi.core.lang.Lang
import com.avshishi.core.lang.LanguageDetector
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class VoiceOption(val name: String, val lang: Lang, val offline: Boolean, val quality: Int)

/** Reads answers aloud. Mixed Hebrew/English sentences are split so each part gets the right voice. */
class Speaker(context: Context, private val arbiter: MicArbiter? = null) {
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        _ready.value = status == TextToSpeech.SUCCESS
    }

    /** Utterances queued or playing, and callers waiting for the last one to end. */
    private val pending: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val waiters = ConcurrentHashMap<String, CompletableDeferred<Unit>>()

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = finished(utteranceId)
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finished(utteranceId)
            override fun onError(utteranceId: String?, errorCode: Int) = finished(utteranceId)
            override fun onStop(utteranceId: String?, interrupted: Boolean) = finished(utteranceId)
        })
    }

    private fun finished(id: String?) {
        id ?: return
        pending.remove(id)
        waiters.remove(id)?.complete(Unit)
        if (pending.isEmpty()) arbiter?.set(MicUser.SPEAKING, false)
    }

    var pitch = 0.85f
    var rate = 1.0f
    var chosenVoices: Map<Lang, String?> = emptyMap()

    private fun langOf(locale: Locale): Lang? = when (locale.language) {
        "he", "iw" -> Lang.HE
        "en" -> Lang.EN
        "fr" -> Lang.FR
        else -> null
    }

    fun voices(): List<VoiceOption> = runCatching {
        tts.voices.orEmpty().mapNotNull { v ->
            val lang = langOf(v.locale) ?: return@mapNotNull null
            VoiceOption(v.name, lang, !v.isNetworkConnectionRequired, v.quality)
        }.sortedWith(compareBy<VoiceOption> { it.lang }.thenByDescending { it.offline }.thenByDescending { it.quality }.thenBy { it.name })
    }.getOrDefault(emptyList())

    private fun voiceFor(lang: Lang): Voice? {
        val all = runCatching { tts.voices.orEmpty() }.getOrDefault(emptySet())
        chosenVoices[lang]?.let { name -> all.firstOrNull { it.name == name }?.let { return it } }
        return all.filter { langOf(it.locale) == lang && !it.isNetworkConnectionRequired }
            .maxByOrNull { it.quality }
    }

    fun hasVoice(lang: Lang): Boolean = voiceFor(lang) != null

    fun speak(text: String) {
        enqueue(text, null)
    }

    /** Speaks and returns when the whole text was read, stopped, or failed. */
    suspend fun speakAndWait(text: String) {
        if (text.isBlank()) return
        withTimeoutOrNull(3_000) { ready.first { it } } ?: return
        val done = CompletableDeferred<Unit>()
        if (!enqueue(text, done)) return
        // A safety net in case the engine never reports the end.
        withTimeoutOrNull(15_000L + text.length * 150L) { done.await() }
    }

    private fun enqueue(text: String, done: CompletableDeferred<Unit>?): Boolean {
        if (!_ready.value || text.isBlank()) return false
        stop()
        tts.setPitch(pitch)
        tts.setSpeechRate(rate)
        val segments = LanguageDetector.segments(text.replace(Regex("[*#`_]"), " ")).filter { it.text.isNotBlank() }
        if (segments.isEmpty()) return false
        val ids = segments.map { UUID.randomUUID().toString() }
        pending += ids
        done?.let { waiters[ids.last()] = it }
        arbiter?.set(MicUser.SPEAKING, true)
        segments.forEachIndexed { i, seg ->
            val voice = voiceFor(seg.lang)
            if (voice != null) tts.voice = voice else tts.language = Locale.forLanguageTag(seg.lang.bcp47)
            if (tts.speak(seg.text, TextToSpeech.QUEUE_ADD, null, ids[i]) != TextToSpeech.SUCCESS) finished(ids[i])
        }
        return true
    }

    fun preview(voiceName: String, lang: Lang) {
        if (!_ready.value) return
        tts.stop()
        tts.setPitch(pitch)
        tts.setSpeechRate(rate)
        tts.voices.orEmpty().firstOrNull { it.name == voiceName }?.let { tts.voice = it }
        val sample = when (lang) {
            Lang.HE -> "שלום, אני אבשישי. המערכות מוכנות."
            Lang.EN -> "Hello, I am Avshishi. All systems are ready."
            Lang.FR -> "Bonjour, je suis Avshishi. Tous les systèmes sont prêts."
        }
        stop()
        val id = UUID.randomUUID().toString()
        pending += id
        arbiter?.set(MicUser.SPEAKING, true)
        if (tts.speak(sample, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) finished(id)
    }

    fun stop() {
        runCatching { tts.stop() }
        pending.clear()
        waiters.values.forEach { it.complete(Unit) }
        waiters.clear()
        arbiter?.set(MicUser.SPEAKING, false)
    }

    fun shutdown() { runCatching { tts.shutdown() } }
}
