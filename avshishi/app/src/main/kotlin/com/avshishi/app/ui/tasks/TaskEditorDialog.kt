package com.avshishi.app.ui.tasks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.avshishi.app.ui.theme.AvColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class TaskDraft(val title: String, val due: LocalDateTime?, val category: String, val notes: String)

private val dateFmt = DateTimeFormatter.ofPattern("d/M/yyyy")
private val timeFmt = DateTimeFormatter.ofPattern("H:mm")

/** Edit a task before approving it. Dates are typed as 25/12/2026 and times as 9:00. */
@Composable
fun TaskEditorDialog(
    initial: TaskDraft,
    title: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (TaskDraft) -> Unit,
) {
    var name by remember { mutableStateOf(initial.title) }
    var date by remember { mutableStateOf(initial.due?.toLocalDate()?.format(dateFmt).orEmpty()) }
    var time by remember { mutableStateOf(initial.due?.toLocalTime()?.format(timeFmt).orEmpty()) }
    var category by remember { mutableStateOf(initial.category) }
    var notes by remember { mutableStateOf(initial.notes) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("מה צריך לעשות") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(date, { date = it }, label = { Text("תאריך (25/12/2026)") }, modifier = Modifier.weight(1.4f), singleLine = true)
                    OutlinedTextField(time, { time = it }, label = { Text("שעה (9:00)") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                OutlinedTextField(category, { category = it }, label = { Text("קטגוריה") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(notes, { notes = it }, label = { Text("הערות") }, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = AvColors.Danger, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) { error = "צריך לכתוב מה המשימה"; return@TextButton }
                val due: LocalDateTime? = if (date.isBlank() && time.isBlank()) null else {
                    val d = if (date.isBlank()) LocalDate.now() else runCatching { LocalDate.parse(date.trim(), dateFmt) }.getOrNull()
                    val t = if (time.isBlank()) LocalTime.of(9, 0) else runCatching { LocalTime.parse(time.trim(), timeFmt) }.getOrNull()
                    if (d == null || t == null) { error = "התאריך או השעה לא בפורמט הנכון"; return@TextButton }
                    LocalDateTime.of(d, t)
                }
                onConfirm(TaskDraft(name.trim(), due, category.trim().ifBlank { "כללי" }, notes.trim()))
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}
