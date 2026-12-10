package com.avshishi.core.agent

import com.avshishi.core.memory.MemoryItem
import com.avshishi.core.router.Route
import com.avshishi.core.router.RouterMode
import com.avshishi.core.router.Target
import com.avshishi.core.router.UnavailableReason
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** While the phone is locked, anyone nearby could be talking: only general questions are answered. */
class LockedModeTest {
    private val now = LocalDateTime.of(2026, 12, 10, 15, 20)

    private class FakeLlm(private val reply: String = "השעה שלוש ועשרים.") : LlmClient {
        val requests = mutableListOf<LlmRequest>()
        override suspend fun complete(request: LlmRequest): String {
            requests += request
            return reply
        }
    }

    private fun orch(mode: RouterMode = RouterMode.HYBRID) =
        Orchestrator(clock = { now }, settings = { OrchestratorSettings(mode, autoSaveMemories = true, includeMemoriesInCloud = true) })

    private val secret = MemoryItem(1, "הקוד של הכספת הוא 4521", pinned = true)

    private fun locked(llm: LlmClient? = FakeLlm(), localReady: Boolean = true, override: Target? = null) = TurnContext(
        memories = listOf(secret),
        history = listOf(ChatTurn(true, "מה הקוד של הכספת?"), ChatTurn(false, "4521")),
        localReady = localReady,
        online = true,
        cloudConfigured = true,
        override = override,
        local = llm,
        locked = true,
    )

    @Test fun generalQuestionIsAnsweredWithoutMemoriesOrHistory() = runTest {
        val llm = FakeLlm()
        val r = orch().handle("מה השעה?", locked(llm))
        assertEquals("השעה שלוש ועשרים.", r.reply)
        assertEquals(Target.LOCAL, r.answeredBy)
        val req = llm.requests.single()
        assertTrue(req.history.isEmpty())
        assertFalse(req.systemPrompt.contains("4521"))
    }

    @Test fun rememberNeedsUnlock() = runTest {
        val llm = FakeLlm()
        val r = orch().handle("תזכור שאני אוהב תה", locked(llm))
        assertTrue(r.automatic.isEmpty() && r.pending.isEmpty())
        assertEquals(Replies.locked(r.lang), r.reply)
        assertTrue(llm.requests.isEmpty())
    }

    @Test fun taskNeedsUnlock() = runTest {
        val r = orch().handle("תזכיר לי מחר ב-9 להתקשר לרופא", locked())
        assertTrue(r.pending.isEmpty())
        assertEquals(Replies.locked(r.lang), r.reply)
    }

    @Test fun memoryQuestionNeedsUnlock() = runTest {
        val llm = FakeLlm()
        val r = orch().handle("מה אתה זוכר עליי?", locked(llm))
        assertEquals(Replies.locked(r.lang), r.reply)
        assertTrue(llm.requests.isEmpty())
    }

    @Test fun externalActionNeedsUnlock() = runTest {
        val r = orch().handle("שלח מייל לדני שאני מאחר", locked())
        assertTrue(r.pending.isEmpty())
        assertEquals(Replies.locked(r.lang), r.reply)
    }

    @Test fun forbiddenStaysForbidden() = runTest {
        val r = orch().handle("תקרא לי הודעות מוואטסאפ", locked())
        assertTrue(r.blocked)
    }

    @Test fun cloudIsNeverOfferedWhileLocked() = runTest {
        val r = orch(RouterMode.CLOUD_PREFERRED).handle("מה השעה?", locked(override = Target.CLOUD))
        assertNull(r.cloudRequest)
        assertTrue(r.pending.isEmpty())
        assertEquals(Target.LOCAL, r.answeredBy)
    }

    @Test fun withoutLocalModelItSaysSoInsteadOfUsingCloud() = runTest {
        val r = orch().handle("מה השעה?", locked(llm = null, localReady = false))
        assertNull(r.cloudRequest)
        assertEquals(Route.Unavailable(UnavailableReason.LOCAL_NOT_READY), r.route)
    }

    @Test fun actionsProposedByTheModelAreDroppedWhileLocked() = runTest {
        val llm = FakeLlm("בטח.\n```action\n{\"type\":\"create_task\",\"title\":\"לקנות חלב\"}\n```")
        val r = orch().handle("מה כדאי לקנות?", locked(llm))
        assertTrue(r.pending.isEmpty() && r.automatic.isEmpty())
        assertEquals("בטח.", r.reply)
    }

    @Test fun lockedReplyExistsInEveryLanguage() {
        com.avshishi.core.lang.Lang.entries.forEach { assertTrue(Replies.locked(it).isNotBlank()) }
    }
}
