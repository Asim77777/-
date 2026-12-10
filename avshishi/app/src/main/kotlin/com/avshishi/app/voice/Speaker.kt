package com.avshishi.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import com.avshishi.core.lang.Lang
import com.avshishi.core.lang.LanguageDetector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class VoiceOption(val name: String, val lang: Lang, val offline: Boolean, val quality: Int)

/** Reads answers aloud. Mixed Hebrew/English sentences are split so each part gets the right voice. */
class Speaker(context: Context) {
    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        _ready.value = status == TextToSpeech.SUCCESS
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
        if (!_ready.value || text.isBlank()) return
        tts.stop()
        tts.setPitch(pitch)
        tts.setSpeechRate(rate)
        LanguageDetector.segments(text.replace(Regex("[*#`_]"), " ")).forEach { seg ->
            val voice = voiceFor(seg.lang)
            if (voice != null) tts.voice = voice else tts.language = Locale.forLanguageTag(seg.lang.bcp47)
            tts.speak(seg.text, TextToSpeech.QUEUE_ADD, null, UUID.randomUUID().toString())
        }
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
        tts.speak(sample, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stop() { runCatching { tts.stop() } }

    fun shutdown() { runCatching { tts.shutdown() } }
}
