package com.avshishi.app.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avshishi.app.ai.DownloadState
import com.avshishi.app.ai.EngineState
import com.avshishi.app.ai.ModelCatalog
import com.avshishi.app.ai.ModelSpec
import com.avshishi.app.data.AppSettings
import com.avshishi.app.data.LocalBackend
import com.avshishi.app.ui.AvTopBar
import com.avshishi.app.ui.Format
import com.avshishi.app.ui.RadioRow
import com.avshishi.app.ui.SectionCard
import com.avshishi.app.ui.StatusLine
import com.avshishi.app.ui.SwitchRow
import com.avshishi.app.ui.theme.AvColors
import com.avshishi.core.router.RouterMode

@Composable
fun ModelsScreen(vm: AdminViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    Scaffold(containerColor = AvColors.Background, topBar = { AvTopBar("מודלים ומוח", onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LocalModelSection(vm, s)
            EngineSection(vm, s)
            RouterSection(vm, s)
            CloudSection(vm, s)
        }
    }
    MessageDialog(vm)
}

@Composable
fun LocalModelSection(vm: AdminViewModel, s: AppSettings) {
    val download by vm.download.collectAsStateWithLifecycle()
    val verify by vm.verifyProgress.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<ModelSpec?>(null) }
    var deleting by remember { mutableStateOf<ModelSpec?>(null) }

    SectionCard("מודל מקומי (על הטלפון)", subtitle = "המוח שרץ בטלפון עצמו, בלי אינטרנט ובלי לשלוח דבר. יורד פעם אחת ונבדק בחתימת SHA-256.") {
        ModelCatalog.models.forEach { spec ->
            val installed = s.verifiedModelId == spec.id
            val active = s.modelId == spec.id && s.modelDownloadId >= 0
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${spec.displayName} · ${Format.bytes(spec.sizeBytes)} · ${spec.license}", style = MaterialTheme.typography.bodyLarge)
                Text(spec.description, style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim)
                when {
                    installed -> Row(Modifier.fillMaxWidth()) {
                        Text("מותקן ומאומת ✓", color = AvColors.Ok, modifier = Modifier.weight(1f).padding(top = 12.dp))
                        TextButton(onClick = { deleting = spec }) { Text("מחק מהטלפון", color = AvColors.Danger) }
                    }
                    active || (s.modelId == spec.id && download is DownloadState.Verifying) -> {
                        when (val d = download) {
                            is DownloadState.Running -> {
                                val frac = if (d.total > 0) d.downloaded.toFloat() / d.total else 0f
                                LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                                Text(
                                    "${Format.bytes(d.downloaded)} מתוך ${Format.bytes(if (d.total > 0) d.total else spec.sizeBytes)}" +
                                        if (d.paused) " · ממתין (רשת Wi-Fi או מקום פנוי)" else "",
                                    style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
                                )
                            }
                            DownloadState.Verifying -> {
                                LinearProgressIndicator(progress = { verify }, modifier = Modifier.fillMaxWidth())
                                Text("בודק תקינות (SHA-256)…", style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim)
                            }
                            else -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (download !is DownloadState.Verifying) TextButton(onClick = { vm.cancelDownload() }) { Text("בטל הורדה") }
                    }
                    else -> {
                        val failed = download as? DownloadState.Failed
                        if (failed != null && s.modelId == spec.id) Text(failed.reason, color = AvColors.Danger, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { confirm = spec }, enabled = s.modelDownloadId < 0) { Text(if (failed != null && s.modelId == spec.id) "נסה שוב" else "הורד") }
                    }
                }
            }
        }
        SwitchRow(
            "להוריד גם בחבילת גלישה", s.downloadOverMobileData,
            { v -> vm.update("הורדה בחבילת גלישה: ${if (v) "מותר" else "Wi-Fi בלבד"}") { it.copy(downloadOverMobileData = v) } },
            hint = "כבוי = רק ב-Wi-Fi. הקובץ גדול (2.6GB ומעלה). השינוי חל על ההורדה הבאה.",
        )
    }

    confirm?.let { spec ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("להוריד את ${spec.displayName}?") },
            text = {
                Text(
                    "גודל: ${Format.bytes(spec.sizeBytes)}. מקור: huggingface.co (litert-community), רישיון ${spec.license}.\n" +
                        "ההורדה רצה ברקע ומופיעה בשורת ההתראות. בסיום הקובץ נבדק בחתימת SHA-256, ורק אז הוא נטען." +
                        if (ModelCatalog.byId(s.verifiedModelId) != null) "\nהמודל הנוכחי יישאר עד שתמחק אותו." else "",
                )
            },
            confirmButton = { TextButton(onClick = { confirm = null; vm.downloadModel(spec) }) { Text("הורד") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("ביטול") } },
        )
    }
    deleting?.let { spec ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("למחוק את ${spec.displayName}?") },
            text = { Text("בלי מודל מקומי אבשישי יוכל לענות רק דרך הענן, ובאישור שלך בכל פעם. אפשר להוריד שוב בכל עת.") },
            confirmButton = { TextButton(onClick = { deleting = null; vm.deleteModel(spec) }) { Text("מחק", color = AvColors.Danger) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("ביטול") } },
        )
    }
}

@Composable
private fun EngineSection(vm: AdminViewModel, s: AppSettings) {
    val engine by vm.engine.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val download by vm.download.collectAsStateWithLifecycle()
    SectionCard("מנוע הרצה", subtitle = "GPU מהיר יותר. אם ה-GPU של הטלפון לא נתמך, אבשישי עובר למעבד באופן אוטומטי.") {
        LocalBackend.entries.forEach { b ->
            RadioRow(
                AdminViewModel.backendLabel(b), s.localBackend == b, { vm.setBackend(b) },
                hint = when (b) {
                    LocalBackend.AUTO -> "מומלץ: GPU ואם נכשל, מעבד"
                    LocalBackend.GPU -> "GPU בלבד"
                    LocalBackend.CPU -> "איטי יותר, הכי יציב"
                },
            )
        }
        StatusLine(
            "מצב המנוע",
            when (val e = engine) {
                EngineState.Idle -> "לא נטען (ייטען בשאלה הראשונה)"
                EngineState.Loading -> "נטען…"
                is EngineState.Ready -> "פעיל על ${e.backend}"
                is EngineState.Failed -> "שגיאה: ${e.message}"
            },
            when (engine) { is EngineState.Ready -> true; is EngineState.Failed -> false; else -> null },
        )
        if (vm.gpuCrashedBefore) {
            Text("בפעם הקודמת ה-GPU קרס, ולכן אבשישי משתמש במעבד.", color = AvColors.Approval, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { vm.resetGpu() }) { Text("נסה שוב GPU") }
        }
        OutlinedButton(onClick = { vm.testLocal() }, enabled = !busy && download == DownloadState.Ready) {
            Text(if (busy) "טוען…" else "טען ובדוק עכשיו")
        }
    }
}

@Composable
private fun RouterSection(vm: AdminViewModel, s: AppSettings) {
    SectionCard("ניתוב בין מקומי לענן", subtitle = "בכל מצב, שליחה לענן מחייבת אישור שלך לכל בקשה. אפשר גם לבחור ידנית בשיחה עצמה.") {
        RadioRow("מקומי בלבד", s.routerMode == RouterMode.LOCAL_ONLY, { vm.update("ניתוב: מקומי בלבד") { it.copy(routerMode = RouterMode.LOCAL_ONLY) } },
            hint = "ענן רק אם תבחר בו ידנית בשיחה, וגם אז באישור")
        RadioRow("משולב (מומלץ)", s.routerMode == RouterMode.HYBRID, { vm.update("ניתוב: משולב") { it.copy(routerMode = RouterMode.HYBRID) } },
            hint = "מקומי כברירת מחדל; ענן מוצע רק כשהמקומי לא זמין")
        RadioRow("ענן קודם", s.routerMode == RouterMode.CLOUD_PREFERRED, { vm.update("ניתוב: ענן קודם") { it.copy(routerMode = RouterMode.CLOUD_PREFERRED) } },
            hint = "תשובות טובות יותר בעברית; כל שאלה תוצג לאישור לפני שליחה")
    }
}

@Composable
fun CloudSection(vm: AdminViewModel, s: AppSettings) {
    val keySet by vm.cloudKeySet.collectAsStateWithLifecycle()
    val models by vm.geminiModels.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var key by remember { mutableStateOf("") }

    SectionCard("ענן: Gemini (לא חובה)", subtitle = "לשאלות שהמודל המקומי מתקשה בהן. לפני כל שליחה תראה בדיוק מה יישלח ותאשר.") {
        StatusLine("מפתח API", if (keySet) "שמור (מוצפן)" else "לא הוגדר", if (keySet) true else null)
        if (!keySet) {
            Text(
                "איך משיגים מפתח חינמי: בדפדפן בטלפון פתח aistudio.google.com ← Get API key ← Create API key, העתק והדבק כאן.",
                style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
            )
            OutlinedTextField(
                key, { key = it }, label = { Text("מפתח API") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = { vm.saveGeminiKey(key); key = "" }, enabled = key.isNotBlank() && !busy) { Text("שמור ובדוק") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.loadGeminiModels() }, enabled = !busy) { Text(if (busy) "בודק…" else "בדוק וטען מודלים") }
                TextButton(onClick = { vm.removeGeminiKey() }) { Text("מחק מפתח", color = AvColors.Danger) }
            }
            StatusLine("מודל ענן", s.geminiModel.ifBlank { "ברירת מחדל (${com.avshishi.app.ai.GeminiClient.DEFAULT_MODEL})" }, null)
            models.take(30).forEach { m ->
                RadioRow(m.removePrefix("models/"), s.geminiModel == m, { vm.update("מודל ענן: ${m.removePrefix("models/")}") { it.copy(geminiModel = m) } })
            }
        }
        SwitchRow(
            "לצרף זיכרונות אישיים לשאלות לענן", s.includeMemoriesInCloud,
            { v -> vm.update("זיכרונות בשאלות לענן: ${if (v) "מותר" else "אסור"}") { it.copy(includeMemoriesInCloud = v) } },
            hint = "כבוי (מומלץ) = לענן נשלחת רק השאלה עצמה.",
        )
        Text(
            "שים לב: בשכבה החינמית של Gemini, Google עשויה להשתמש בתוכן הבקשות לשיפור השירות. אל תשלח מידע רגיש.",
            style = MaterialTheme.typography.bodySmall, color = AvColors.Approval,
        )
    }
}

@Composable
fun MessageDialog(vm: AdminViewModel) {
    val message by vm.message.collectAsStateWithLifecycle()
    message?.let { m ->
        AlertDialog(
            onDismissRequest = { vm.clearMessage() },
            text = { Text(m) },
            confirmButton = { TextButton(onClick = { vm.clearMessage() }) { Text("הבנתי") } },
        )
    }
}
