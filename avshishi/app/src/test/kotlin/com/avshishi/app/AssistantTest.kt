package com.avshishi.app

import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.MemoryEntity
import com.avshishi.app.data.TaskEntity
import com.avshishi.core.agent.ChatTurn
import com.avshishi.core.agent.LlmClient
import com.avshishi.core.agent.LlmRequest
import com.avshishi.core.agent.Orchestrator
import com.avshishi.core.agent.OrchestratorSettings
import com.avshishi.core.memory.MemoryItem
import com.avshishi.core.policy.ProposedAction
import com.avshishi.core.router.RouterMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class AssistantTest {
    private val now = LocalDateTime.of(2026, 12, 10, 15, 20)

    private class Ports(reply: String = "בסדר.") : AssistantPorts, ExecutorPorts {
        val messages = mutableListOf<Triple<Boolean, String, String>>()
        val spoken = mutableListOf<String>()
        val shown = mutableListOf<Long>()
        val cancelled = mutableListOf<Long>()
        val tasks = mutableListOf<TaskEntity>()
        val log = mutableListOf<Pair<AuditType, AuditOutcome>>()
        val requests = mutableListOf<LlmRequest>()
        var memoryList = listOf(MemoryItem(1, "אני אוהב תה"))

        override suspend fun saveMessage(fromUser: Boolean, text: String, source: String) { messages += Triple(fromUser, text, source) }
        override suspend fun history() = listOf(ChatTurn(true, "שלום"), ChatTurn(false, "שלום לך"))
        override suspend fun memories() = memoryList
        override fun localReady() = true
        override val local: LlmClient = LlmClient { requests += it; reply }
        override val cloud: LlmClient = LlmClient { "ענן" }
        override fun online() = true
        override fun cloudConfigured() = true
        override suspend fun audit(type: AuditType, description: String, outcome: AuditOutcome) { log += type to outcome }
        override fun speakChatReply(text: String) { spoken += text }
        override fun showApprovalNotification(card: ApprovalCardModel) { shown += card.id }
        override fun cancelApprovalNotification(cardId: Long) { cancelled += cardId }

        override suspend fun addTask(task: TaskEntity): Long { tasks += task; return tasks.size.toLong() }
        override suspend fun addMemory(memory: MemoryEntity) = 1L
        override suspend fun deleteMemory(id: Long) {}
        override fun scheduleReminder(taskId: Long, atMillis: Long, title: String) {}
    }

    private fun assistant(p: Ports) = Assistant(
        Orchestrator({ now }, { OrchestratorSettings(RouterMode.HYBRID, autoSaveMemories = true) }),
        ActionExecutor(p, ZoneOffset.UTC) { now.toInstant(ZoneOffset.UTC).toEpochMilli() },
        p,
    )

    @Test fun voiceProposalWaitsInANotificationAndIsNotSpokenByTheChat() = runTest {
        val p = Ports()
        val a = assistant(p)
        val out = a.ask("תזכיר לי מחר ב-9 להתקשר לרופא", Origin.VOICE)!!
        assertEquals(1, out.newCards.size)
        assertEquals(listOf(out.newCards.single().id), p.shown)
        assertTrue(p.spoken.isEmpty())
        assertTrue(p.tasks.isEmpty())
        assertEquals("voice", p.messages.first().third)
    }

    @Test fun approvingFromTheNotificationCreatesTheTaskOnce() = runTest {
        val p = Ports()
        val a = assistant(p)
        val id = a.ask("תזכיר לי מחר ב-9 להתקשר לרופא", Origin.VOICE)!!.newCards.single().id
        assertTrue(a.approve(id, origin = Origin.VOICE) is ApproveOutcome.Done)
        assertEquals(1, p.tasks.size)
        assertEquals(listOf(id), p.cancelled)
        assertTrue(a.cards.value.isEmpty())
        // the same card answered again (the chat card, a second tap) does nothing
        assertEquals(ApproveOutcome.NotFound, a.approve(id))
        assertEquals(1, p.tasks.size)
    }

    @Test fun denyingDoesNothingAndClosesTheNotification() = runTest {
        val p = Ports()
        val a = assistant(p)
        val id = a.ask("שלח מייל לדני שאני מאחר", Origin.VOICE)!!.newCards.single().id
        assertTrue(a.deny(id))
        assertEquals(listOf(id), p.cancelled)
        assertEquals(AuditOutcome.DENIED, p.log.last().second)
        assertEquals(false, a.deny(id))
    }

    @Test fun unknownCardIsNotFound() = runTest {
        assertEquals(ApproveOutcome.NotFound, assistant(Ports()).approve(42))
    }

    @Test fun chatRepliesAreSpokenAndShowNoNotification() = runTest {
        val p = Ports()
        val a = assistant(p)
        val out = a.ask("תזכיר לי מחר ב-9 להתקשר לרופא", Origin.CHAT)!!
        assertEquals(1, out.newCards.size)
        assertTrue(p.shown.isEmpty())
        assertEquals(1, p.spoken.size)
    }

    @Test fun lockedVoiceRequestUsesNoMemoriesOrHistory() = runTest {
        val p = Ports()
        val a = assistant(p)
        val out = a.ask("מה השעה?", Origin.VOICE, locked = true)!!
        assertEquals("בסדר.", out.reply)
        val req = p.requests.single()
        assertTrue(req.history.isEmpty())
        assertTrue("אני אוהב תה" !in req.systemPrompt)
    }

    @Test fun lockedVoiceRequestForATaskAsksToUnlock() = runTest {
        val p = Ports()
        val out = assistant(p).ask("תזכיר לי מחר ב-9 להתקשר לרופא", Origin.VOICE, locked = true)!!
        assertTrue(out.newCards.isEmpty())
        assertTrue(p.shown.isEmpty())
        assertTrue(out.reply!!.contains("נעול"))
    }

    @Test fun dismissAllClosesEveryCardWithoutDoingAnything() = runTest {
        val p = Ports()
        val a = assistant(p)
        a.ask("תזכיר לי מחר ב-9 להתקשר לרופא", Origin.VOICE)
        a.ask("שלח מייל לדני", Origin.VOICE)
        a.dismissAll()
        assertTrue(a.cards.value.isEmpty())
        assertEquals(2, p.cancelled.size)
        assertTrue(p.tasks.isEmpty())
        assertTrue(p.log.all { it.second == AuditOutcome.DISMISSED })
    }

    @Test fun blankRequestIsIgnored() = runTest {
        assertNull(assistant(Ports()).ask("   ", Origin.VOICE))
    }
}
