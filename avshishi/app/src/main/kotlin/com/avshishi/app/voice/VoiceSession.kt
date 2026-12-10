package com.avshishi.app.voice

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.core.content.getSystemService
import com.avshishi.app.AppContainer
import com.avshishi.app.Origin
import com.avshishi.app.data.AppSettings
import com.avshishi.core.lang.Lang
import com.avshishi.core.lang.LanguageDetector
import com.avshishi.core.policy.ProposedAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What happens after "אבשישי": a short tone, the request is heard, answered by the same assistant
 * as the chat, and the answer is read aloud. Proposals are never approved by voice: they wait in
 * a notification for a tap.
 */
class VoiceSession(private val context: Context, private val c: AppContainer) {
    private sealed interface Heard {
        data class Text(val text: String) : Heard
        data class Problem(val problem: SttProblem) : Heard
        data object Nothing : Heard
    }

    suspend fun run(locked: Boolean) = c.arbiter.holding(MicUser.VOICE_SESSION) {
        val s = c.settings.value ?: AppSettings()
        signal()
        when (val heard = listen(s)) {
            is Heard.Text -> answer(heard.text, locked)
            is Heard.Problem -> c.speaker.speakAndWait(problemLine(heard.problem, s.listenLang))
            Heard.Nothing -> Unit
        }
    }

    private suspend fun answer(text: String, locked: Boolean) {
        val out = c.assistant.ask(text, Origin.VOICE, locked = locked)
        val lang = out?.result?.lang ?: LanguageDetector.detect(text)
        if (out == null) {
            c.speaker.speakAndWait(busyLine(lang))
            return
        }
        val parts = buildList {
            out.reply?.let(::add)
            if (out.newCards.isNotEmpty()) add(waitingLine(lang, out.newCards.map { it.action }))
        }
        c.speaker.speakAndWait(parts.joinToString(" "))
    }

    /** A short tone and a tap, so the user knows Avshishi is listening. */
    private suspend fun signal() {
        runCatching {
            context.getSystemService<VibratorManager>()?.defaultVibrator
                ?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        }
        val tone = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70) }.getOrNull() ?: return
        try {
            tone.startTone(ToneGenerator.TONE_PROP_ACK, 150)
            delay(250) // let the tone end before the recognizer opens the microphone
        } finally {
            tone.release()
        }
    }

    /** Speech recognition must run on the main thread. A separate recognizer from the chat screen's. */
    private suspend fun listen(s: AppSettings): Heard = withContext(Dispatchers.Main) {
        val input = SpeechInput(context)
        try {
            input.start(s.listenLang, s.sttAllowNetwork)
            val end = withTimeoutOrNull(LISTEN_TIMEOUT_MS) { input.state.first { it is SttState.Final || it is SttState.Error } }
            when (end) {
                is SttState.Final -> Heard.Text(end.text)
                is SttState.Error -> if (end.problem == SttProblem.NOTHING_HEARD) Heard.Nothing else Heard.Problem(end.problem)
                else -> Heard.Nothing
            }
        } finally {
            input.stop()
        }
    }

    companion object {
        private const val LISTEN_TIMEOUT_MS = 20_000L

        fun waitingLine(lang: Lang, actions: List<ProposedAction>): String {
            val cloud = actions.any { it is ProposedAction.SendToCloud }
            val task = actions.filterIsInstance<ProposedAction.CreateTask>().firstOrNull()
            return when (lang) {
                Lang.HE -> buildString {
                    task?.let { append("פרטי התזכורת: ${it.title}. ") }
                    append(if (cloud) "הבקשה מחכה לך באפליקציה, כדי שתראה בדיוק מה יישלח." else "היא מחכה לאישור שלך בהתראה. לא יבוצע דבר בלי לחיצה שלך.")
                }
                Lang.EN -> buildString {
                    task?.let { append("The reminder: ${it.title}. ") }
                    append(if (cloud) "It is waiting in the app, so you can see exactly what would be sent." else "It is waiting for your tap in the notification. Nothing happens without it.")
                }
                Lang.FR -> buildString {
                    task?.let { append("Le rappel : ${it.title}. ") }
                    append(if (cloud) "La demande vous attend dans l'application, pour voir exactement ce qui serait envoyé." else "Elle attend votre validation dans la notification. Rien ne se fait sans vous.")
                }
            }
        }

        fun problemLine(problem: SttProblem, lang: Lang): String = when (lang) {
            Lang.HE -> when (problem) {
                SttProblem.NO_PERMISSION -> "חסרה הרשאת מיקרופון. פתח את אבשישי."
                SttProblem.NEEDS_NETWORK_CONSENT, SttProblem.LANGUAGE_PACK_MISSING, SttProblem.NO_RECOGNIZER ->
                    "אני לא יכול לזהות דיבור כרגע. פתח את אבשישי כדי להגדיר זיהוי דיבור."
                else -> "זיהוי הדיבור נכשל. נסה שוב."
            }
            Lang.EN -> when (problem) {
                SttProblem.NO_PERMISSION -> "The microphone permission is missing. Please open Avshishi."
                SttProblem.NEEDS_NETWORK_CONSENT, SttProblem.LANGUAGE_PACK_MISSING, SttProblem.NO_RECOGNIZER ->
                    "I cannot recognize speech right now. Open Avshishi to set up speech recognition."
                else -> "Speech recognition failed. Please try again."
            }
            Lang.FR -> when (problem) {
                SttProblem.NO_PERMISSION -> "L'autorisation du micro manque. Ouvrez Avshishi."
                SttProblem.NEEDS_NETWORK_CONSENT, SttProblem.LANGUAGE_PACK_MISSING, SttProblem.NO_RECOGNIZER ->
                    "Je ne peux pas reconnaître la parole pour l'instant. Ouvrez Avshishi pour la configurer."
                else -> "La reconnaissance vocale a échoué. Réessayez."
            }
        }

        fun busyLine(lang: Lang) = when (lang) {
            Lang.HE -> "אני עדיין עונה על הבקשה הקודמת."
            Lang.EN -> "I am still answering the previous request."
            Lang.FR -> "Je réponds encore à la demande précédente."
        }
    }
}
