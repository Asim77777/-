package com.avshishi.app.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avshishi.app.ai.DownloadState
import com.avshishi.app.ai.EngineState
import com.avshishi.app.ai.ModelCatalog
import com.avshishi.app.data.ChatMessageEntity
import com.avshishi.app.ui.AvTopBar
import com.avshishi.app.voice.SttProblem
import com.avshishi.app.voice.SttState
import com.avshishi.app.ui.theme.AvColors
import com.avshishi.core.lang.Lang
import com.avshishi.core.router.RouterMode
import com.avshishi.core.router.Target

@Composable
fun ChatScreen(vm: ChatViewModel, listenTick: Int, onListenConsumed: () -> Unit, onOpenModels: () -> Unit) {
    val context = LocalContext.current
    val messages by vm.messages.collectAsStateWithLifecycle()
    val cards by vm.cards.collectAsStateWithLifecycle()
    val thinking by vm.thinking.collectAsStateWithLifecycle()
    val partial by vm.partial.collectAsStateWithLifecycle()
    val engine by vm.engine.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val stt by vm.stt.collectAsStateWithLifecycle()
    val target by vm.target.collectAsStateWithLifecycle()
    val download by vm.download.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var micDenied by remember { mutableStateOf(false) }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.listen() else micDenied = true
    }
    fun startMic() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.listen()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }
    LaunchedEffect(listenTick) { if (listenTick > 0) { onListenConsumed(); startMic() } }

    val listState = rememberLazyListState()
    val itemCount = messages.size + cards.size + (if (thinking) 1 else 0)
    LaunchedEffect(itemCount, partial.length / 40) { if (itemCount > 0) listState.animateScrollToItem(itemCount - 1) }

    val localReady = settings?.verifiedModelId != null
    val status = when {
        !localReady && download is DownloadState.Running -> "מוריד מודל מקומי…" to null
        localReady && settings?.routerMode != RouterMode.CLOUD_PREFERRED -> {
            val name = ModelCatalog.byId(settings?.verifiedModelId)?.displayName ?: "מקומי"
            val e = when (val st = engine) {
                EngineState.Loading -> " · טוען…"
                is EngineState.Ready -> " · ${st.backend}"
                is EngineState.Failed -> " · תקלה"
                EngineState.Idle -> ""
            }
            "מקומי · $name$e" to true
        }
        vm.cloudConfigured -> "ענן באישור · Gemini" to (if (online) true else false)
        else -> "לא הוגדר מודל" to false
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        AvTopBar(
            title = "אבשישי",
            actions = {
                IconButton(onClick = vm::stopSpeaking) { Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = "הפסק הקראה") }
                IconButton(onClick = vm::newConversation) { Icon(Icons.Filled.Add, contentDescription = "שיחה חדשה") }
            },
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusChip(status.first, status.second, onClick = if (status.second != true) onOpenModels else null)
            if (!online) StatusChip("ללא רשת", null, null)
            Spacer(Modifier.weight(1f))
            TargetChip("מקומי", target == Target.LOCAL) { vm.setTarget(if (target == Target.LOCAL) null else Target.LOCAL) }
            TargetChip("ענן", target == Target.CLOUD) { vm.setTarget(if (target == Target.CLOUD) null else Target.CLOUD) }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.isEmpty() && cards.isEmpty() && !thinking) item { Welcome(localReady || vm.cloudConfigured, onOpenModels) }
            items(messages, key = { "m${it.id}" }) { Bubble(it) }
            if (thinking) item(key = "thinking") { Thinking(partial) }
            items(cards, key = { "c${it.id}" }) { card ->
                ApprovalCard(card, onApprove = { vm.approve(card, it) }, onDeny = { vm.deny(card) })
            }
        }

        InputBar(
            input = input,
            onInput = { input = it },
            stt = stt,
            enabled = !thinking,
            listenLang = settings?.listenLang ?: Lang.HE,
            onLang = vm::setListenLang,
            onSend = { vm.send(input); input = "" },
            onMic = { if (stt is SttState.Listening) vm.stopListening() else startMic() },
        )
    }

    (stt as? SttState.Error)?.let { err ->
        when (err.problem) {
            SttProblem.NEEDS_NETWORK_CONSENT -> AlertDialog(
                onDismissRequest = vm::dismissSttProblem,
                title = { Text("זיהוי דיבור") },
                text = { Text("אין בטלפון זיהוי דיבור מקומי זמין. אפשר להשתמש בשירות הדיבור המקוון של Google: ההקלטה תישלח ל-Google לתמלול. לאפשר?") },
                confirmButton = { TextButton(onClick = { vm.allowOnlineSpeech(true, retry = true) }) { Text("אפשר") } },
                dismissButton = { TextButton(onClick = { vm.allowOnlineSpeech(false, retry = false) }) { Text("רק מקומי") } },
            )
            SttProblem.LANGUAGE_PACK_MISSING -> AlertDialog(
                onDismissRequest = vm::dismissSttProblem,
                title = { Text("חסרה חבילת שפה") },
                text = { Text("לזיהוי דיבור מקומי בשפה הזו צריך להוריד חבילת שפה (פעם אחת). אפשר גם לאפשר את השירות המקוון של Google.") },
                confirmButton = { TextButton(onClick = { vm.downloadLanguagePack() }) { Text("הורד חבילת שפה") } },
                dismissButton = { TextButton(onClick = { vm.allowOnlineSpeech(true, retry = true) }) { Text("השתמש בשירות המקוון") } },
            )
            SttProblem.NOTHING_HEARD -> LaunchedEffect(err) { vm.dismissSttProblem() }
            else -> AlertDialog(
                onDismissRequest = vm::dismissSttProblem,
                title = { Text("זיהוי דיבור") },
                text = {
                    Text(
                        when (err.problem) {
                            SttProblem.NO_PERMISSION -> "אין הרשאת מיקרופון. אפשר לתת אותה בהגדרות האפליקציה."
                            SttProblem.NO_RECOGNIZER -> "לא נמצא שירות זיהוי דיבור בטלפון."
                            else -> "זיהוי הדיבור נכשל. נסה שוב."
                        },
                    )
                },
                confirmButton = { TextButton(onClick = vm::dismissSttProblem) { Text("סגור") } },
            )
        }
    }
    if (micDenied) {
        AlertDialog(
            onDismissRequest = { micDenied = false },
            title = { Text("מיקרופון") },
            text = { Text("בלי הרשאת מיקרופון אפשר לכתוב לאבשישי בטקסט. אפשר לתת הרשאה בכל רגע מהגדרות האפליקציה.") },
            confirmButton = { TextButton(onClick = { micDenied = false }) { Text("הבנתי") } },
        )
    }
}

@Composable
private fun StatusChip(text: String, good: Boolean?, onClick: (() -> Unit)?) {
    val color = when (good) { true -> AvColors.Accent; false -> AvColors.Approval; null -> AvColors.TextDim }
    Surface(
        shape = RoundedCornerShape(50),
        color = AvColors.Surface,
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f)),
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).background(color, CircleShape))
            Spacer(Modifier.size(6.dp))
            Text(text, style = MaterialTheme.typography.labelSmall, color = color)
        }
    }
}

@Composable
private fun TargetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label, style = MaterialTheme.typography.labelSmall) })
}

@Composable
private fun Welcome(ready: Boolean, onOpenModels: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(96.dp).border(2.dp, AvColors.Accent, CircleShape).padding(18.dp)
                .border(1.dp, AvColors.Accent.copy(alpha = 0.5f), CircleShape).padding(20.dp)
                .background(AvColors.Accent, CircleShape),
        )
        Text("אבשישי מוכן", style = MaterialTheme.typography.headlineSmall)
        Text(
            "לחץ על המיקרופון ודבר, או כתוב. למשל: \"תזכיר לי מחר ב-9 להתקשר לרופא\", \"תזכור שאני מעדיף קפה בלי סוכר\".",
            style = MaterialTheme.typography.bodyMedium, color = AvColors.TextDim, textAlign = TextAlign.Center,
        )
        if (!ready) TextButton(onClick = onOpenModels) { Text("הורד את המודל המקומי או הוסף מפתח Gemini ←") }
    }
}

@Composable
private fun Bubble(m: ChatMessageEntity) {
    if (m.source == "status") {
        Text(m.text, style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        return
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.Start else Arrangement.End) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp, topEnd = 16.dp,
                bottomStart = if (m.fromUser) 4.dp else 16.dp, bottomEnd = if (m.fromUser) 16.dp else 4.dp,
            ),
            color = if (m.fromUser) AvColors.AccentDim else AvColors.Surface,
            border = if (m.fromUser) null else BorderStroke(1.dp, AvColors.Outline),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(m.text, style = MaterialTheme.typography.bodyLarge)
                if (!m.fromUser && m.source.isNotEmpty() && m.source != "system") {
                    Text(
                        if (m.source == "cloud") "ענה: Gemini (ענן)" else "ענה: מודל מקומי",
                        style = MaterialTheme.typography.labelSmall, color = AvColors.TextDim,
                    )
                }
            }
        }
    }
}

@Composable
private fun Thinking(partial: String) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (partial.isNotBlank()) {
            Surface(shape = RoundedCornerShape(16.dp), color = AvColors.Surface, border = BorderStroke(1.dp, AvColors.Outline)) {
                Text(partial, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(14.dp))
            }
        } else {
            Text("חושב…", style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim)
        }
        LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = AvColors.Accent, trackColor = AvColors.Surface)
    }
}

@Composable
private fun InputBar(
    input: String,
    onInput: (String) -> Unit,
    stt: SttState,
    enabled: Boolean,
    listenLang: Lang,
    onLang: (Lang) -> Unit,
    onSend: () -> Unit,
    onMic: () -> Unit,
) {
    val listening = stt is SttState.Listening
    Surface(color = AvColors.Background) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (stt is SttState.Listening) {
                val s = stt
                Text(
                    s.partial.ifBlank { "מקשיב…" } + if (s.onDevice) "" else "  (שירות מקוון)",
                    style = MaterialTheme.typography.bodyMedium, color = AvColors.Accent,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MicButton(listening = listening, enabled = enabled, onClick = onMic)
                OutlinedTextField(
                    value = input,
                    onValueChange = onInput,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("כתוב לאבשישי…") },
                    maxLines = 4,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = AvColors.Outline),
                )
                IconButton(onClick = onSend, enabled = enabled && input.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "שלח", tint = if (enabled && input.isNotBlank()) AvColors.Accent else AvColors.TextDim)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("שפת האזנה:", style = MaterialTheme.typography.labelSmall, color = AvColors.TextDim)
                listOf(Lang.HE to "עברית", Lang.EN to "English", Lang.FR to "Français").forEach { (l, name) ->
                    FilterChip(selected = listenLang == l, onClick = { onLang(l) }, label = { Text(name, style = MaterialTheme.typography.labelSmall) })
                }
            }
        }
    }
}

@Composable
private fun MicButton(listening: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f, targetValue = if (listening) 1.12f else 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse), label = "scale",
    )
    Box(
        Modifier.size(56.dp).scale(scale)
            .background(if (listening) AvColors.Accent else AvColors.AccentDim, CircleShape)
            .clickable(enabled = enabled || listening, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
            contentDescription = if (listening) "עצור האזנה" else "דבר",
            tint = if (listening) AvColors.Background else AvColors.Text,
        )
    }
}
