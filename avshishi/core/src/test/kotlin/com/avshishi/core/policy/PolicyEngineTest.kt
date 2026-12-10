package com.avshishi.core.policy

import com.avshishi.core.intent.ExternalKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class PolicyEngineTest {
    private val engine = PolicyEngine(autoSaveMemories = true)

    @Test fun createTaskRequiresApproval() {
        val d = engine.evaluate(ProposedAction.CreateTask("לקנות חלב", LocalDateTime.of(2026, 12, 11, 9, 0)))
        assertTrue(d is PolicyDecision.RequiresApproval)
    }

    @Test fun cloudSendRequiresApproval() =
        assertTrue(engine.evaluate(ProposedAction.SendToCloud("Gemini", "מה זה חור שחור?")) is PolicyDecision.RequiresApproval)

    @Test fun externalActionRequiresApprovalAndIsSimulated() {
        val d = engine.evaluate(ProposedAction.External(ExternalKind.EMAIL, "שליחת מייל לדני"))
        assertTrue(d is PolicyDecision.RequiresApproval)
        assertTrue((d as PolicyDecision.RequiresApproval).simulated)
    }

    @Test fun explicitMemoryIsAutomaticWhenEnabled() =
        assertTrue(engine.evaluate(ProposedAction.SaveMemory("אוהב קפה", explicit = true)) is PolicyDecision.Automatic)

    @Test fun suggestedMemoryNeedsApproval() =
        assertTrue(engine.evaluate(ProposedAction.SaveMemory("אוהב קפה", explicit = false)) is PolicyDecision.RequiresApproval)

    @Test fun explicitMemoryNeedsApprovalWhenAutoSaveOff() =
        assertTrue(PolicyEngine(autoSaveMemories = false).evaluate(ProposedAction.SaveMemory("x", explicit = true)) is PolicyDecision.RequiresApproval)

    @Test fun deleteMemoryRequiresApproval() =
        assertTrue(engine.evaluate(ProposedAction.DeleteMemory(5, "ישן")) is PolicyDecision.RequiresApproval)

    @Test fun anythingTouchingWhatsappIsBlocked() {
        assertTrue(engine.evaluate(ProposedAction.CreateTask("לשלוח הודעה בוואטסאפ לדני", null)) is PolicyDecision.Blocked)
        assertTrue(engine.evaluate(ProposedAction.SendToCloud("Gemini", "read my whatsapp")) is PolicyDecision.Blocked)
    }

    @Test fun googlePhotosBlocked() =
        assertTrue(engine.evaluate(ProposedAction.External(ExternalKind.FILES, "סריקת Google Photos")) is PolicyDecision.Blocked)

    @Test fun paymentsAreBlocked() =
        assertTrue(engine.evaluate(ProposedAction.External(ExternalKind.PAYMENT, "העברה")) is PolicyDecision.Blocked)

    @Test fun onlyExplicitApproveExecutes() {
        assertTrue(ApprovalOutcome.from(UserResponse.APPROVE).execute)
        assertFalse(ApprovalOutcome.from(UserResponse.DENY).execute)
        assertFalse(ApprovalOutcome.from(UserResponse.DISMISSED).execute)
        assertFalse(ApprovalOutcome.from(null).execute)
        assertEquals(UserResponse.DISMISSED, ApprovalOutcome.from(null).response)
    }
}
