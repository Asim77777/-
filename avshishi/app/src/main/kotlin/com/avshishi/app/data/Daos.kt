package com.avshishi.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memories ORDER BY pinned DESC, createdAt DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories")
    suspend fun all(): List<MemoryEntity>

    @Insert suspend fun insert(memory: MemoryEntity): Long
    @Update suspend fun update(memory: MemoryEntity)
    @Delete suspend fun delete(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM memories")
    suspend fun clear()
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY status ASC, CASE WHEN dueAt IS NULL THEN 1 ELSE 0 END, dueAt ASC, createdAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun all(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun get(id: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE status = 'OPEN' AND reminderAt IS NOT NULL")
    suspend fun withReminders(): List<TaskEntity>

    @Insert suspend fun insert(task: TaskEntity): Long
    @Update suspend fun update(task: TaskEntity)
    @Delete suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks")
    suspend fun clear()
}

@Dao
interface AuditDao {
    @Query("SELECT * FROM audit ORDER BY time DESC LIMIT 500")
    fun observeRecent(): Flow<List<AuditEntity>>

    @Query("SELECT * FROM audit ORDER BY time ASC")
    suspend fun all(): List<AuditEntity>

    @Insert suspend fun insert(entry: AuditEntity): Long

    @Query("DELETE FROM audit WHERE time < :before")
    suspend fun deleteOlderThan(before: Long)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat ORDER BY id ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat ORDER BY id DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<ChatMessageEntity>

    @Insert suspend fun insert(message: ChatMessageEntity): Long

    @Query("DELETE FROM chat")
    suspend fun clear()
}
