package com.avshishi.app

import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.MemoryEntity
import com.avshishi.app.data.TaskEntity
import com.avshishi.core.intent.ExternalKind
import com.avshishi.core.policy.ProposedAction
import com.avshishi.core.policy.UserResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class ActionExecutorTest {
    private val zone = ZoneOffset.UTC
    private val now = LocalDateTime.of(2026, 12, 10, 15, 20)

    private class Fakes : ExecutorPorts {
        val tasks = mutableListOf<TaskEntity>()
        val memories = mutableListOf<MemoryEntity>()
        val deleted = mutableListOf<Long>()
        val scheduled = mutableListOf<Triple<Long, Long, String>>()
        val log = mutableListOf<Triple<AuditType, String, AuditOutcome>>()
        override suspend fun addTask(task: TaskEntity): Long { tasks += task; return tasks.size.toLong() }
        override suspend fun addMemory(memory: MemoryEntity): Long { memories += memory; return memories.size.toLong() }
        override suspend fun deleteMemory(id: Long) { deleted += id }
        override fun scheduleReminder(taskId: Long, atMillis: Long, title: String) { scheduled += Triple(taskId, atMillis, title) }
        override suspend fun audit(type: AuditType, description: String, outcome: AuditOutcome) { log += Triple(type, description, outcome) }
    }

    private fun executor(f: Fakes) = ActionExecutor(f, zone) { now.toInstant(zone).toEpochMilli() }

    @Test fun approvedTaskIsCreatedAndReminderScheduled() = runTest {
        val f = Fakes()
        val due = LocalDateTime.of(2026, 12, 11, 9, 0)
        val r = executor(f).resolve(ProposedAction.CreateTask("להתקשר לרופא", due), UserResponse.APPROVE)
        assertTrue(r is ExecutionResult.Done)
        assertEquals("להתקשר לרופא", f.tasks.single().title)
        assertEquals(due.toInstant(zone).toEpochMilli(), f.scheduled.single().second)
        assertEquals(AuditOutcome.APPROVED, f.log.single().third)
    }

    @Test fun pastDueTaskIsCreatedWithoutReminder() = runTest {
        val f = Fakes()
        executor(f).resolve(ProposedAction.CreateTask("x", LocalDateTime.of(2026, 1, 1, 9, 0)), UserResponse.APPROVE)
        assertEquals(1, f.tasks.size)
        assertTrue(f.scheduled.isEmpty())
    }

    @Test fun deniedDoesNothingButIsLogged() = runTest {
        val f = Fakes()
        val r = executor(f).resolve(ProposedAction.CreateTask("x", null), UserResponse.DENY)
        assertTrue(r is ExecutionResult.Rejected)
        assertTrue(f.tasks.isEmpty())
        assertEquals(AuditOutcome.DENIED, f.log.single().third)
    }

    @Test fun noAnswerMeansNo() = runTest {
        val f = Fakes()
        executor(f).resolve(ProposedAction.SaveMemory("x", explicit = false), null)
        assertTrue(f.memories.isEmpty())
        assertEquals(AuditOutcome.DISMISSED, f.log.single().third)
    }

    @Test fun externalActionIsOnlySimulated() = runTest {
        val f = Fakes()
        val r = executor(f).resolve(ProposedAction.External(ExternalKind.EMAIL, "מייל לדני"), UserResponse.APPROVE)
        assertTrue(r is ExecutionResult.Simulated)
        assertTrue(f.tasks.isEmpty() && f.memories.isEmpty())
        assertEquals(AuditOutcome.SIMULATED, f.log.single().third)
    }

    @Test fun approvedCloudSendProceeds() = runTest {
        val f = Fakes()
        val r = executor(f).resolve(ProposedAction.SendToCloud("Gemini", "שאלה"), UserResponse.APPROVE)
        assertTrue(r is ExecutionResult.ProceedToCloud)
        assertEquals(AuditType.CLOUD, f.log.single().first)
    }

    @Test fun automaticMemoryIsSavedAndLoggedAsAutomatic() = runTest {
        val f = Fakes()
        executor(f).automatic(ProposedAction.SaveMemory("אוהב תה", explicit = true))
        assertEquals("אוהב תה", f.memories.single().content)
        assertEquals(AuditOutcome.AUTOMATIC, f.log.single().third)
    }

    @Test fun approvedMemoryDeletion() = runTest {
        val f = Fakes()
        executor(f).resolve(ProposedAction.DeleteMemory(7, "ישן"), UserResponse.APPROVE)
        assertEquals(listOf(7L), f.deleted)
    }
}
