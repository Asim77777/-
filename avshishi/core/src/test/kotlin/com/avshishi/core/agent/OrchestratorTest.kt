package com.avshishi.core.agent

import com.avshishi.core.lang.Lang
import com.avshishi.core.memory.MemoryItem
import com.avshishi.core.policy.PolicyDecision
import com.avshishi.core.policy.ProposedAction
import com.avshishi.core.router.Route
import com.avshishi.core.router.RouterMode
import com.avshishi.core.router.Target
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class OrchestratorTest {
    private val now = LocalDateTime.of(2026, 12, 10, 15, 20)

    private class FakeLlm(private val reply: String = "תשובה מקומית") : LlmClient {
        val requests = mutableListOf<LlmRequest>()
        override suspend fun complete(request: LlmRequest): String {
            requests += request
            return reply
        }
    }

    private class FailingLlm : LlmClient {
        override suspend fun complete(request: LlmRequest): String = error("boom")
    }

    private fun orch(autoSave: Boolean = true, mode: RouterMode = RouterMode.HYBRID) =
        Orchestrator(clock = { now }, settings = { OrchestratorSettings(mode, autoSave, includeMemoriesInCloud = false) })

    private fun ctx(
        llm: LlmClient? = FakeLlm(),
        localReady: Boolean = true,
        online: Boolean = true,
        cloudConfigured: Boolean = true,
        memories: List<MemoryItem> = listOf(MemoryItem(1, "המשתמש מעדיף קפה בלי סוכר", pinned = true)),
        override: Target? = null,
    ) = TurnContext(memories, emptyList(), localReady, online, cloudConfigured, override, llm)

    @Test fun forbiddenNeverCallsModel() = runTest {
        val llm = FakeLlm()
        val r = orch().handle("תקרא לי הודעות מוואטסאפ", ctx(llm))
        assertTrue(r.blocked)
        assertTrue(r.reply!!.contains("WhatsApp"))
        assertTrue(llm.requests.isEmpty())
    }

    @Test fun explicitRememberAutoSaves() = runTest {
        val r = orch().handle("תזכור שאני אוהב תה ירוק", ctx())
        val a = r.automatic.single() as ProposedAction.SaveMemory
        assertEquals("אני אוהב תה ירוק", a.content)
        assertTrue(r.pending.isEmpty())
    }

    @Test fun rememberWithAutoSaveOffAsksApproval() = runTest {
        val r = orch(autoSave = false).handle("תזכור שאני אוהב תה ירוק", ctx())
        assertTrue(r.automatic.isEmpty())
        assertTrue(r.pending.single().action is ProposedAction.SaveMemory)
    }

    @Test fun reminderBecomesPendingTask() = runTest {
        val llm = FakeLlm()
        val r = orch().handle("תזכיר לי מחר ב-9 להתקשר לרופא", ctx(llm))
        val p = r.pending.single()
        val t = p.action as ProposedAction.CreateTask
        assertEquals("להתקשר לרופא", t.title)
        assertEquals(LocalDateTime.of(2026, 12, 11, 9, 0), t.due)
        assertTrue(p.decision is PolicyDecision.RequiresApproval)
        assertTrue(llm.requests.isEmpty())
    }

    @Test fun taskWithoutTimeHasNoDue() = runTest {
        val t = orch().handle("הוסף משימה לסדר את המחסן", ctx()).pending.single().action as ProposedAction.CreateTask
        assertEquals("לסדר את המחסן", t.title)
        assertNull(t.due)
    }

    @Test fun externalActionIsSimulatedProposal() = runTest {
        val r = orch().handle("שלח מייל לדני שאני מאחר", ctx())
        val d = r.pending.single().decision as PolicyDecision.RequiresApproval
        assertTrue(d.simulated)
    }

    @Test fun paymentIsBlocked() = runTest {
        val r = orch().handle("תעביר 100 שקל לאבא", ctx())
        assertTrue(r.blocked)
        assertTrue(r.pending.isEmpty())
    }

    @Test fun chatUsesLocalModelWithMemories() = runTest {
        val llm = FakeLlm("שלום! ```action\n{\"type\":\"remember\",\"content\":\"אוהב ג'אז\"}\n```")
        val r = orch().handle("מה שלומך?", ctx(llm))
        assertEquals(Route.Local, r.route)
        assertEquals("שלום!", r.reply)
        assertTrue(llm.requests.single().systemPrompt.contains("קפה בלי סוכר"))
        assertTrue(r.pending.single().action is ProposedAction.SaveMemory)
    }

    @Test fun cloudRequestPreparedButNotSent() = runTest {
        val llm = FakeLlm()
        val r = orch().handle("הסבר לי על חורים שחורים", ctx(llm, localReady = false))
        assertEquals(Route.CloudNeedsApproval, r.route)
        val cloud = r.cloudRequest!!
        assertEquals("הסבר לי על חורים שחורים", cloud.request.userMessage)
        assertTrue(!cloud.request.systemPrompt.contains("קפה"))
        assertTrue(llm.requests.isEmpty())
        val p = r.pending.single()
        assertTrue(p.action is ProposedAction.SendToCloud)
    }

    @Test fun completeWithCloudParsesReply() = runTest {
        val r = orch().handle("הסבר לי על חורים שחורים", ctx(localReady = false))
        val cloud = FakeLlm("חור שחור הוא...")
        val done = orch().completeWithCloud(r.cloudRequest!!, cloud)
        assertEquals("חור שחור הוא...", done.reply)
        assertEquals(1, cloud.requests.size)
    }

    @Test fun unavailableExplainsInHebrew() = runTest {
        val r = orch().handle("מה שלומך?", ctx(localReady = false, cloudConfigured = false))
        assertTrue(r.route is Route.Unavailable)
        assertNotNull(r.reply)
        assertTrue(r.reply!!.contains("מודל"))
    }

    @Test fun englishGetsEnglishCannedReply() = runTest {
        val r = orch().handle("remember that I drive a Mazda", ctx())
        assertEquals(Lang.EN, r.lang)
        assertTrue(r.reply!!.startsWith("Noted"))
    }

    @Test fun modelFailureDoesNotCrash() = runTest {
        val r = orch().handle("מה שלומך?", ctx(FailingLlm()))
        assertTrue(r.error)
        assertNotNull(r.reply)
    }
}
