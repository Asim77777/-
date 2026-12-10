package com.avshishi.app.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "memories", indices = [Index("notebook")])
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val content: String,
    val notebook: String = "כללי",
    val category: String = "כללי",
    val source: String = "user",
    val createdAt: Long = System.currentTimeMillis(),
    val confidence: Float = 1f,
    val pinned: Boolean = false,
)

enum class TaskStatus { OPEN, DONE }

@Entity(tableName = "tasks", indices = [Index("status")])
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    val category: String = "כללי",
    val dueAt: Long? = null,
    val reminderAt: Long? = null,
    val status: TaskStatus = TaskStatus.OPEN,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "audit", indices = [Index("time")])
data class AuditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val time: Long = System.currentTimeMillis(),
    val type: String,
    val description: String,
    val outcome: String,
)

/** The current conversation only. Cleared on "new conversation": no transcript archive (blueprint §2). */
@Entity(tableName = "chat")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromUser: Boolean,
    val text: String,
    val source: String = "",
    val time: Long = System.currentTimeMillis(),
)
