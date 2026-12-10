package com.avshishi.core.policy

import com.avshishi.core.intent.ExternalKind
import com.avshishi.core.intent.IntentClassifier
import java.time.LocalDateTime

/** Everything Avshishi can propose. Nothing here runs without passing [PolicyEngine]. */
sealed interface ProposedAction {
    data class CreateTask(val title: String, val due: LocalDateTime?, val category: String = "כללי", val notes: String = "") : ProposedAction
    data class SaveMemory(val content: String, val explicit: Boolean, val notebook: String = "כללי") : ProposedAction
    data class DeleteMemory(val id: Long, val content: String) : ProposedAction
    data class SendToCloud(val provider: String, val payload: String) : ProposedAction
    data class External(val kind: ExternalKind, val summary: String) : ProposedAction

    /** Text that the policy checks for forbidden services. */
    val inspectText: String
        get() = when (this) {
            is CreateTask -> "$title $notes"
            is SaveMemory -> content
            is DeleteMemory -> content
            is SendToCloud -> payload
            is External -> summary
        }
}

sealed interface PolicyDecision {
    /** Allowed without a prompt. Only explicit "remember that…" when auto-save is on (blueprint §16). */
    data object Automatic : PolicyDecision
    data class RequiresApproval(val reason: String, val simulated: Boolean = false) : PolicyDecision
    data class Blocked(val reason: String) : PolicyDecision
}

enum class UserResponse { APPROVE, DENY, DISMISSED }

/** Fail-safe: only an explicit approve executes. A closed dialog, a timeout or no answer means no. */
data class ApprovalOutcome(val response: UserResponse, val execute: Boolean) {
    companion object {
        fun from(response: UserResponse?): ApprovalOutcome {
            val r = response ?: UserResponse.DISMISSED
            return ApprovalOutcome(r, r == UserResponse.APPROVE)
        }
    }
}

class PolicyEngine(private val autoSaveMemories: Boolean) {
    fun evaluate(action: ProposedAction): PolicyDecision {
        IntentClassifier.forbiddenTargetIn(action.inspectText)?.let {
            return PolicyDecision.Blocked("forbidden:${it.name}")
        }
        return when (action) {
            is ProposedAction.SaveMemory ->
                if (action.explicit && autoSaveMemories) PolicyDecision.Automatic
                else PolicyDecision.RequiresApproval("memory")
            is ProposedAction.CreateTask -> PolicyDecision.RequiresApproval("task")
            is ProposedAction.DeleteMemory -> PolicyDecision.RequiresApproval("delete_memory")
            is ProposedAction.SendToCloud -> PolicyDecision.RequiresApproval("cloud")
            is ProposedAction.External -> when (action.kind) {
                ExternalKind.PAYMENT -> PolicyDecision.Blocked("payments")
                else -> PolicyDecision.RequiresApproval("external", simulated = true)
            }
        }
    }
}
