package com.avshishi.app.backup

import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import com.avshishi.app.data.AppDatabase
import com.avshishi.app.data.AuditLog
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.MemoryEntity
import com.avshishi.app.data.SettingsRepository
import com.avshishi.app.data.TaskEntity
import com.avshishi.app.data.TaskStatus
import com.avshishi.core.backup.AuditDto
import com.avshishi.core.backup.BackupCrypto
import com.avshishi.core.backup.BackupData
import com.avshishi.core.backup.BackupFormat
import com.avshishi.core.backup.MemoryDto
import com.avshishi.core.backup.TaskDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Encrypted backup to a file the user picks, and restore from one. Secrets (API key) are never included. */
class BackupManager(
    private val resolver: ContentResolver,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val audit: AuditLog,
    private val afterRestore: suspend () -> Unit,
) {
    private val crypto = BackupCrypto()

    suspend fun export(uri: Uri, password: CharArray) = withContext(Dispatchers.Default) {
        val s = settings.flow.first()
        val data = BackupData(
            createdAt = System.currentTimeMillis(),
            memories = db.memories().all().map { MemoryDto(it.id, it.content, it.notebook, it.category, it.source, it.createdAt, it.confidence, it.pinned) },
            tasks = db.tasks().all().map { TaskDto(it.id, it.title, it.notes, it.category, it.dueAt, it.reminderAt, it.status.name, it.createdAt) },
            settings = settings.toBackupMap(s),
            audit = db.audit().all().map { AuditDto(it.id, it.time, it.type, it.description, it.outcome) },
        )
        val bytes = crypto.encrypt(BackupFormat.encode(data).toByteArray(), password)
        withContext(Dispatchers.IO) {
            resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: error("cannot write")
        }
        audit.log(AuditType.BACKUP, "גיבוי מוצפן נשמר (${data.memories.size} זיכרונות, ${data.tasks.size} משימות)", AuditOutcome.APPROVED)
    }

    suspend fun import(uri: Uri, password: CharArray) = withContext(Dispatchers.Default) {
        val bytes = withContext(Dispatchers.IO) { resolver.openInputStream(uri)?.use { it.readBytes() } } ?: error("cannot read")
        val data = BackupFormat.decode(crypto.decrypt(bytes, password).toString(Charsets.UTF_8))
        db.withTransaction {
            db.memories().clear()
            db.tasks().clear()
            data.memories.forEach { db.memories().insert(MemoryEntity(it.id, it.content, it.notebook, it.category, it.source, it.createdAt, it.confidence, it.pinned)) }
            data.tasks.forEach {
                db.tasks().insert(
                    TaskEntity(it.id, it.title, it.notes, it.category, it.dueAt, it.reminderAt,
                        runCatching { TaskStatus.valueOf(it.status) }.getOrDefault(TaskStatus.OPEN), it.createdAt),
                )
            }
        }
        settings.update { settings.fromBackupMap(it, data.settings) }
        afterRestore()
        audit.log(AuditType.BACKUP, "שוחזר גיבוי (${data.memories.size} זיכרונות, ${data.tasks.size} משימות)", AuditOutcome.APPROVED)
    }
}
