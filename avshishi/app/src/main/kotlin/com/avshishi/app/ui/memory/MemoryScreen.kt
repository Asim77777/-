package com.avshishi.app.ui.memory

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.avshishi.app.AppContainer
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.MemoryEntity
import com.avshishi.app.ui.AvTopBar
import com.avshishi.app.ui.Format
import com.avshishi.app.ui.chat.toCore
import com.avshishi.app.ui.theme.AvColors
import com.avshishi.core.memory.MemoryRanker
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MemoryViewModel(private val c: AppContainer) : ViewModel() {
    val memories = c.db.memories().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(existing: MemoryEntity?, content: String, notebook: String) = viewModelScope.launch {
        if (existing == null) c.db.memories().insert(MemoryEntity(content = content, notebook = notebook))
        else c.db.memories().update(existing.copy(content = content, notebook = notebook))
        c.audit.log(AuditType.MEMORY, (if (existing == null) "נוסף ידנית: " else "נערך: ") + content, AuditOutcome.APPROVED)
    }

    fun togglePin(m: MemoryEntity) = viewModelScope.launch { c.db.memories().update(m.copy(pinned = !m.pinned)) }

    fun delete(m: MemoryEntity) = viewModelScope.launch {
        c.db.memories().delete(m)
        c.audit.log(AuditType.MEMORY, "נמחק: ${m.content}", AuditOutcome.APPROVED)
    }
}

@Composable
fun MemoryScreen(vm: MemoryViewModel) {
    val all by vm.memories.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<MemoryEntity?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<MemoryEntity?>(null) }
    val shown = if (query.isBlank()) all else {
        val ids = MemoryRanker.rank(query, all.map { it.toCore() }, 200).map { it.id }.toSet()
        all.filter { it.id in ids || it.content.contains(query, ignoreCase = true) || it.notebook.contains(query, ignoreCase = true) }
    }

    Scaffold(
        containerColor = AvColors.Background,
        topBar = { AvTopBar("זיכרון") },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }, containerColor = AvColors.Accent) { Icon(Icons.Filled.Add, contentDescription = "הוסף לזיכרון") }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                OutlinedTextField(query, { query = it }, placeholder = { Text("חיפוש בזיכרון…") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text(
                    "נשמר רק בטלפון, במסד נתונים מוצפן. פריט נעוץ נכלל תמיד בהקשר של אבשישי.",
                    style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim, modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (all.isEmpty()) item {
                Text("הזיכרון ריק. אמור \"תזכור ש…\" כדי לשמור העדפה או החלטה.", color = AvColors.TextDim, modifier = Modifier.padding(top = 24.dp))
            }
            items(shown, key = { it.id }) { m ->
                Surface(shape = RoundedCornerShape(14.dp), color = AvColors.Surface, border = BorderStroke(1.dp, if (m.pinned) AvColors.AccentDim else AvColors.Outline)) {
                    Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m.content, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "${m.notebook} · ${Format.stamp(m.createdAt)}" + if (m.source == "suggested") " · הוצע ואושר" else "",
                                style = MaterialTheme.typography.bodySmall, color = AvColors.TextDim,
                            )
                        }
                        IconButton(onClick = { vm.togglePin(m) }) {
                            Icon(if (m.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, contentDescription = "נעיצה", tint = if (m.pinned) AvColors.Accent else AvColors.TextDim)
                        }
                        IconButton(onClick = { editing = m }) { Icon(Icons.Filled.Edit, contentDescription = "ערוך", tint = AvColors.TextDim) }
                        IconButton(onClick = { deleting = m }) { Icon(Icons.Filled.Delete, contentDescription = "מחק", tint = AvColors.TextDim) }
                    }
                }
            }
        }
    }

    if (creating || editing != null) {
        val m = editing
        var content by remember(m) { mutableStateOf(m?.content.orEmpty()) }
        var notebook by remember(m) { mutableStateOf(m?.notebook ?: "כללי") }
        AlertDialog(
            onDismissRequest = { creating = false; editing = null },
            title = { Text(if (m == null) "פריט זיכרון חדש" else "עריכת זיכרון") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(content, { content = it }, label = { Text("מה לזכור") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notebook, { notebook = it }, label = { Text("מחברת (נושא או פרויקט)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (content.isNotBlank()) vm.save(m, content.trim(), notebook.trim().ifBlank { "כללי" })
                    creating = false; editing = null
                }) { Text("שמור") }
            },
            dismissButton = { TextButton(onClick = { creating = false; editing = null }) { Text("ביטול") } },
        )
    }
    deleting?.let { m ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("למחוק מהזיכרון?") },
            text = { Text(m.content) },
            confirmButton = { TextButton(onClick = { deleting = null; vm.delete(m) }) { Text("מחק", color = AvColors.Danger) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("ביטול") } },
        )
    }
}
