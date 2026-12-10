package com.avshishi.app.ui.admin

import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avshishi.app.data.AppSettings
import com.avshishi.app.ui.AvTopBar
import com.avshishi.app.ui.RadioRow
import com.avshishi.app.ui.SectionCard
import com.avshishi.app.ui.StatusLine
import com.avshishi.app.ui.SwitchRow
import com.avshishi.app.ui.theme.AvColors
import com.avshishi.app.voice.VoiceOption
import com.avshishi.core.lang.Lang

private fun langName(l: Lang) = when (l) { Lang.HE -> "עברית"; Lang.EN -> "אנגלית"; Lang.FR -> "צרפתית" }

private fun AppSettings.voiceFor(l: Lang) = when (l) { Lang.HE -> voiceHe; Lang.EN -> voiceEn; Lang.FR -> voiceFr }

@Composable
fun VoiceScreen(vm: AdminViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ready by vm.speakerReady.collectAsStateWithLifecycle()
    val s = settings ?: return
    val context = LocalContext.current
    val voices = remember(ready) { if (ready) vm.voices() else emptyList() }

    Scaffold(containerColor = AvColors.Background, topBar = { AvTopBar("קול ודיבור", onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            WakeWordSection(vm, s)

            SectionCard("תשובות בקול") {
                SwitchRow("להקריא את התשובות", s.speakReplies, { v -> vm.update("הקראת תשובות: ${if (v) "פעיל" else "כבוי"}") { it.copy(speakReplies = v) } })
                var pitch by remember(s.ttsPitch) { mutableFloatStateOf(s.ttsPitch) }
                var rate by remember(s.ttsRate) { mutableFloatStateOf(s.ttsRate) }
                Text("גובה הקול: ${"%.2f".format(pitch)} (נמוך יותר = עמוק יותר)", style = MaterialTheme.typography.bodyMedium)
                Slider(pitch, { pitch = it }, valueRange = 0.5f..1.3f, onValueChangeFinished = { vm.update(null) { it.copy(ttsPitch = pitch) } })
                Text("מהירות דיבור: ${"%.2f".format(rate)}", style = MaterialTheme.typography.bodyMedium)
                Slider(rate, { rate = it }, valueRange = 0.6f..1.5f, onValueChangeFinished = { vm.update(null) { it.copy(ttsRate = rate) } })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.previewDefault(Lang.HE) }) { Text("השמע דוגמה") }
                    OutlinedButton(onClick = { vm.stopSpeaking() }) { Text("עצור") }
                }
            }

            SectionCard(
                "בחירת קול",
                subtitle = "לקול גברי עמוק: השמע את הקולות ובחר. הקולות מגיעים ממנוע ההקראה של הטלפון. קול שמסומן \"דורש רשת\" שולח את הטקסט לשרת.",
            ) {
                if (!ready) Text("מנוע ההקראה עדיין נטען…", color = AvColors.TextDim)
                Lang.entries.forEach { lang ->
                    val forLang = voices.filter { it.lang == lang }
                    Text(langName(lang), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 6.dp))
                    RadioRow("אוטומטי (הקול המקומי הטוב ביותר)", s.voiceFor(lang) == null, { setVoice(vm, lang, null) })
                    if (ready && forLang.isEmpty()) {
                        Text("אין קול ל${langName(lang)} במכשיר. אפשר להתקין דרך הכפתור למטה.", color = AvColors.Approval, style = MaterialTheme.typography.bodySmall)
                    }
                    forLang.forEach { v -> VoiceRow(vm, v, s.voiceFor(lang) == v.name) { setVoice(vm, lang, v.name) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text("התקן קולות") }
                    OutlinedButton(onClick = {
                        runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text("הגדרות הקראה") }
                }
            }

            SectionCard("זיהוי דיבור (מה שאתה אומר)") {
                StatusLine(
                    "זיהוי על המכשיר",
                    if (vm.sttOnDevice) "זמין" else "לא זמין בטלפון",
                    vm.sttOnDevice,
                )
                Text("שפת ההאזנה", style = MaterialTheme.typography.titleSmall)
                Lang.entries.forEach { l ->
                    RadioRow(langName(l), s.listenLang == l, { vm.update("שפת האזנה: ${langName(l)}") { it.copy(listenLang = l) } })
                }
                OutlinedButton(onClick = { vm.downloadLanguagePack(s.listenLang) }, enabled = vm.sttOnDevice) {
                    Text("הורד חבילת דיבור מקומית ל${langName(s.listenLang)}")
                }
                SwitchRow(
                    "לאפשר זיהוי דיבור דרך שרתי Google", s.sttAllowNetwork == true,
                    { v -> vm.update("זיהוי דיבור ברשת: ${if (v) "מותר" else "אסור"}") { it.copy(sttAllowNetwork = v) } },
                    hint = "רק אם אין זיהוי מקומי לשפה. ההקלטה נשלחת ל-Google לתמלול. כבוי = מקומי בלבד.",
                )
                Text(
                    "אם הכפתור לא עובד: בהגדרות הטלפון חפש \"זיהוי דיבור\" או \"speech recognition\" והוסף עברית לזיהוי במכשיר.",
                    style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
                )
            }
        }
    }
    MessageDialog(vm)
}

private fun setVoice(vm: AdminViewModel, lang: Lang, name: String?) =
    vm.update("קול ל${langName(lang)}: ${name ?: "אוטומטי"}") {
        when (lang) {
            Lang.HE -> it.copy(voiceHe = name)
            Lang.EN -> it.copy(voiceEn = name)
            Lang.FR -> it.copy(voiceFr = name)
        }
    }

@Composable
private fun VoiceRow(vm: AdminViewModel, v: VoiceOption, selected: Boolean, onSelect: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            RadioRow(v.name, selected, onSelect, hint = (if (v.offline) "מקומי" else "דורש רשת") + " · איכות ${v.quality}")
        }
        IconButton(onClick = { vm.preview(v.name, v.lang) }) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "השמע", tint = AvColors.Accent)
        }
    }
}
