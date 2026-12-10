package com.avshishi.app.ui.tasks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.avshishi.app.AppContainer
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.TaskEntity
import com.avshishi.app.data.TaskStatus
import com.avshishi.app.reminders.Notifications
import com.avshishi.app.ui.AvTopBar
import com.avshishi.app.ui.Format
import com.avshishi.app.ui.theme.AvColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/** On this screen every tap is itself the user's explicit decision, and each one is logged. */
class TasksViewModel(private val c: AppContainer) : ViewModel() {
    val tasks = c.db.tasks().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun LocalDateTime.millis() = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun toggleDone(t: TaskEntity) = viewModelScope.launch {
        val done = t.status == TaskStatus.OPEN
        c.db.tasks().update(t.copy(status = if (done) TaskStatus.DONE else TaskStatus.OPEN))
        if (done) { c.alarms.cancel(t.id); Notifications.cancel(c.appContext, t.id) }
        else t.reminderAt?.let { c.alarms.schedule(t.id, it, t.title) }
        c.audit.log(AuditType.TASK, (if (done) "סומנה כבוצעה: " else "נפתחה מחדש: ") + t.title, AuditOutcome.APPROVED)
    }

    fun delete(t: TaskEntity) = viewModelScope.launch {
        c.alarms.cancel(t.id)
        c.db.tasks().delete(t)
        c.audit.log(AuditType.TASK, "נמחקה: ${t.title}", AuditOutcome.APPROVED)
    }

    fun save(existing: TaskEntity?, d: TaskDraft) = viewModelScope.launch {
        val due = d.due?.millis()
        val task = (existing ?: TaskEntity(title = d.title)).copy(title = d.title, notes = d.notes, category = d.category, dueAt = due, reminderAt = due)
        val id = if (existing == null) c.db.tasks().insert(task) else { c.db.tasks().update(task); task.id }
        c.alarms.cancel(id)
        if (due != null && due > System.currentTimeMillis() && task.status == TaskStatus.OPEN) c.alarms.schedule(id, due, d.title)
        c.audit.log(AuditType.TASK, (if (existing == null) "נוצרה ידנית: " else "נערכה: ") + d.title, AuditOutcome.APPROVED)
    }
}


@Composable
fun TasksScreen(vm: TasksViewModel) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<TaskEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<TaskEntity?>(null) }

    Scaffold(
        containerColor = AvColors.Background,
        topBar = { AvTopBar("משימות") },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }, containerColor = AvColors.Accent) { Icon(Icons.Filled.Add, contentDescription = "משימה חדשה") }
        },
    ) { padding ->
        if (tasks.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(padding).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("אין משימות עדיין.", style = MaterialTheme.typography.titleMedium)
                Text("אמור לאבשישי \"תזכיר לי…\" או לחץ על +.", color = AvColors.TextDim)
            }
        }
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tasks, key = { it.id }) { t ->
                val done = t.status == TaskStatus.DONE
                Surface(
                    shape = RoundedCornerShape(14.dp), color = AvColors.Surface, border = BorderStroke(1.dp, AvColors.Outline),
                    modifier = Modifier.fillMaxWidth().clickable { editing = t },
                ) {
                    Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = done, onCheckedChange = { vm.toggleDone(t) })
                        Column(Modifier.weight(1f)) {
                            Text(
                                t.title, style = MaterialTheme.typography.bodyLarge,
                                textDecoration = if (done) TextDecoration.LineThrough else null,
                                color = if (done) AvColors.TextDim else AvColors.Text,
                            )
                            val overdue = !done && t.dueAt != null && t.dueAt < System.currentTimeMillis()
                            Text(
                                "${Format.due(t.dueAt)} · ${t.category}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (overdue) AvColors.Danger else AvColors.TextDim,
                            )
                        }
                        IconButton(onClick = { deleting = t }) { Icon(Icons.Filled.Delete, contentDescription = "מחק", tint = AvColors.TextDim) }
                    }
                }
            }
        }
    }

    if (creating) TaskEditorDialog(TaskDraft("", null, "כללי", ""), "משימה חדשה", "שמור", { creating = false }) { creating = false; vm.save(null, it) }
    editing?.let { t ->
        val due = t.dueAt?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) }
        TaskEditorDialog(TaskDraft(t.title, due, t.category, t.notes), "עריכת משימה", "שמור", { editing = null }) { editing = null; vm.save(t, it) }
    }
    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("למחוק את המשימה?") },
            text = { Text(t.title) },
            confirmButton = { TextButton(onClick = { deleting = null; vm.delete(t) }) { Text("מחק", color = AvColors.Danger) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("ביטול") } },
        )
    }
}
