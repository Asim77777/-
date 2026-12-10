package com.avshishi.core.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class MemoryDto(
    val id: Long, val content: String, val notebook: String, val category: String,
    val source: String, val createdAt: Long, val confidence: Float, val pinned: Boolean,
)

@Serializable
data class TaskDto(
    val id: Long, val title: String, val notes: String, val category: String,
    val dueAt: Long?, val reminderAt: Long?, val status: String, val createdAt: Long,
)

@Serializable
data class AuditDto(val id: Long, val time: Long, val type: String, val description: String, val outcome: String)

@Serializable
data class BackupData(
    val version: Int = 1,
    val createdAt: Long,
    val memories: List<MemoryDto>,
    val tasks: List<TaskDto>,
    val settings: Map<String, String> = emptyMap(),
    val audit: List<AuditDto> = emptyList(),
)

object BackupFormat {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun encode(data: BackupData): String = json.encodeToString(BackupData.serializer(), data)
    fun decode(text: String): BackupData = json.decodeFromString(BackupData.serializer(), text)
}
