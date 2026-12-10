package com.avshishi.app.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.ui.AvTopBar
import com.avshishi.app.ui.Format
import com.avshishi.app.ui.theme.AvColors

fun auditTypeLabel(t: String) = when (runCatching { AuditType.valueOf(t) }.getOrNull()) {
    AuditType.TASK -> "משימה"
    AuditType.MEMORY -> "זיכרון"
    AuditType.CLOUD -> "ענן"
    AuditType.EXTERNAL -> "פעולה חיצונית"
    AuditType.BLOCKED -> "חסימה"
    AuditType.SETTINGS -> "הגדרות"
    AuditType.SECURITY -> "אבטחה"
    AuditType.MODEL -> "מודל"
    AuditType.BACKUP -> "גיבוי"
    AuditType.VOICE -> "קול"
    AuditType.ERROR -> "שגיאה"
    null -> t
}

private fun outcomeLabel(o: String) = when (runCatching { AuditOutcome.valueOf(o) }.getOrNull()) {
    AuditOutcome.APPROVED -> "אושר" to AvColors.Ok
    AuditOutcome.DENIED -> "נדחה" to AvColors.Approval
    AuditOutcome.DISMISSED -> "לא נענה: לא בוצע" to AvColors.Approval
    AuditOutcome.AUTOMATIC -> "אוטומטי" to AvColors.Accent
    AuditOutcome.BLOCKED -> "נחסם" to AvColors.Danger
    AuditOutcome.SIMULATED -> "מדומה" to AvColors.Accent
    AuditOutcome.INFO -> "מידע" to AvColors.TextDim
    AuditOutcome.FAILED -> "נכשל" to AvColors.Danger
    null -> o to AvColors.TextDim
}

@Composable
fun AuditScreen(vm: AdminViewModel, onBack: () -> Unit) {
    val entries by vm.audit.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf<AuditType?>(null) }
    val shown = filter?.let { f -> entries.filter { it.type == f.name } } ?: entries

    Scaffold(containerColor = AvColors.Background, topBar = { AvTopBar("יומן פעילות", onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text("הכול") })
                AuditType.entries.forEach { t ->
                    FilterChip(selected = filter == t, onClick = { filter = if (filter == t) null else t }, label = { Text(auditTypeLabel(t.name)) })
                }
            }
            if (shown.isEmpty()) Text("אין רשומות.", color = AvColors.TextDim, modifier = Modifier.padding(24.dp))
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(shown, key = { it.id }) { e ->
                    val (label, color) = outcomeLabel(e.outcome)
                    Surface(shape = RoundedCornerShape(12.dp), color = AvColors.Surface, border = BorderStroke(1.dp, AvColors.Outline)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Row {
                                Text("${auditTypeLabel(e.type)} · ${Format.stamp(e.time)}", style = MaterialTheme.typography.labelMedium, color = AvColors.TextDim, modifier = Modifier.weight(1f))
                                Text(label, style = MaterialTheme.typography.labelMedium, color = color)
                            }
                            Text(e.description, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
