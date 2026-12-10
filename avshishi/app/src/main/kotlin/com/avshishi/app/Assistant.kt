package com.avshishi.app

import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.core.agent.ChatTurn
import com.avshishi.core.agent.CloudRequest
import com.avshishi.core.agent.LlmClient
import com.avshishi.core.agent.Orchestrator
import com.avshishi.core.agent.TurnContext
import com.avshishi.core.agent.TurnResult
import com.avshishi.core.memory.MemoryItem
import com.avshishi.core.policy.ProposedAction
import com.avshishi.core.policy.UserResponse
import com.avshishi.core.router.Target
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A proposal waiting for the user: shown as a card in the chat and, after a voice request, as a notification. */
data class ApprovalCardModel(
    val id: Long,
    val action: ProposedAction,
    val simulated: Boolean,
    val cloud: CloudRequest?,
)

/** Where the request came from: typed or said in the chat, or spoken after the wake word. */
enum class Origin { CHAT, VOICE }

data class TurnOutcome(val reply: String?, val newCards: List<ApprovalCardModel>, val result: TurnResult?)

sealed interface ApproveOutcome {
    /** The card is gone: already answered, or the app was restarted. Nothing was done. */
    data object NotFound : ApproveOutcome
    data class Done(val message: String) : ApproveOutcome
    data class Simulated(val message: String) : ApproveOutcome
    data class Cloud(val outcome: TurnOutcome) : ApproveOutcome
    data object Rejected : ApproveOutcome
}

/** What the assistant needs from the app. Implemented by the container, faked in tests. */
interface AssistantPorts {
    suspend fun saveMessage(fromUser: Boolean, text: String, source: String)
    /** The conversation before the message that was just saved, oldest first. */
    suspend fun history(): List<ChatTurn>
    suspend fun memories(): List<MemoryItem>
    fun localReady(): Boolean
    val local: LlmClient?
    val cloud: LlmClient
    fun online(): Boolean
    fun cloudConfigured(): Boolean
    suspend fun audit(type: AuditType, description: String, outcome: AuditOutcome)
    /** Reads a chat reply aloud, if the user wants spoken replies. */
    fun speakChatReply(text: String)
    fun showApprovalNotification(card: ApprovalCardModel)
    fun cancelApprovalNotification(cardId: Long)
}

/**
 * One conversation, shared by the chat screen and the wake-word voice session: runs a turn,
 * keeps the proposals waiting for approval and carries out the user's answer to them.
 */
class Assistant(
    private val orchestrator: Orchestrator,
    private val executor: ActionExecutor,
    private val ports: AssistantPorts,
) {
    private val _cards = MutableStateFlow<List<ApprovalCardModel>>(emptyList())
    val cards: StateFlow<List<ApprovalCardModel>> = _cards.asStateFlow()

    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking.asStateFlow()

    private val turn = Mutex()
    private var nextCardId = 1L

    /** Runs one request. Returns null if another request is still running. */
    suspend fun ask(text: String, origin: Origin, override: Target? = null, locked: Boolean = false): TurnOutcome? {
        val t = text.trim()
        if (t.isEmpty() || !turn.tryLock()) return null
        _thinking.value = true
        try {
            ports.saveMessage(true, t, if (origin == Origin.VOICE) "voice" else "user")
            val ctx = TurnContext(
                memories = if (locked) emptyList() else ports.memories(),
                history = if (locked) emptyList() else ports.history(),
                localReady = ports.localReady(),
                online = ports.online(),
                cloudConfigured = ports.cloudConfigured(),
                override = override,
                local = ports.local,
                locked = locked,
            )
            return apply(orchestrator.handle(t, ctx), t, origin)
        } finally {
            _thinking.value = false
            turn.unlock()
        }
    }

    private suspend fun apply(r: TurnResult, userText: String, origin: Origin): TurnOutcome {
        r.automatic.forEach { executor.automatic(it) }
        if (r.blocked) ports.audit(AuditType.BLOCKED, "בקשה נחסמה: $userText", AuditOutcome.BLOCKED)
        if (r.error) ports.audit(AuditType.ERROR, "המודל לא הצליח לענות", AuditOutcome.FAILED)
        val source = when (r.answeredBy) { Target.LOCAL -> "local"; Target.CLOUD -> "cloud"; null -> "system" }
        val reply = r.reply?.takeIf { it.isNotBlank() }
        if (reply != null) {
            ports.saveMessage(false, reply, source)
            if (origin == Origin.CHAT) ports.speakChatReply(reply)
        }
        val added = r.pending.map { p ->
            ApprovalCardModel(
                id = synchronized(this) { nextCardId++ },
                action = p.action,
                simulated = p.decision.simulated,
                cloud = if (p.action is ProposedAction.SendToCloud) r.cloudRequest else null,
            )
        }
        if (added.isNotEmpty()) {
            _cards.update { it + added }
            // After a spoken request the screen may be off: the approval waits in a notification.
            if (origin == Origin.VOICE) added.forEach(ports::showApprovalNotification)
        }
        return TurnOutcome(reply, added, r)
    }

    private fun take(cardId: Long): ApprovalCardModel? {
        var taken: ApprovalCardModel? = null
        _cards.getAndUpdate { list -> taken = list.firstOrNull { it.id == cardId }; list.filterNot { it.id == cardId } }
        taken?.let { ports.cancelApprovalNotification(it.id) }
        return taken
    }

    /** Carries out an approved card. A card can be answered once: the second answer finds nothing. */
    suspend fun approve(cardId: Long, edited: ProposedAction? = null, origin: Origin = Origin.CHAT): ApproveOutcome {
        val card = take(cardId) ?: return ApproveOutcome.NotFound
        return when (val res = executor.resolve(edited ?: card.action, UserResponse.APPROVE)) {
            ExecutionResult.ProceedToCloud -> {
                val cloud = card.cloud ?: return ApproveOutcome.Rejected
                turn.withLock {
                    _thinking.value = true
                    try {
                        val payload = (card.action as ProposedAction.SendToCloud).payload
                        ApproveOutcome.Cloud(apply(orchestrator.completeWithCloud(cloud, ports.cloud), payload, origin))
                    } finally {
                        _thinking.value = false
                    }
                }
            }
            is ExecutionResult.Done -> ApproveOutcome.Done(res.message).also { ports.saveMessage(false, "✓ ${res.message}", "status") }
            is ExecutionResult.Simulated -> ApproveOutcome.Simulated(res.message).also { ports.saveMessage(false, "◌ ${res.message}", "status") }
            ExecutionResult.Rejected -> ApproveOutcome.Rejected
        }
    }

    suspend fun deny(cardId: Long): Boolean {
        val card = take(cardId) ?: return false
        executor.resolve(card.action, UserResponse.DENY)
        ports.saveMessage(false, "✗ בוטל. לא בוצע דבר.", "status")
        return true
    }

    /** Closes every open card without carrying it out (unanswered = not approved). */
    suspend fun dismissAll() {
        val open = _cards.getAndUpdate { emptyList() }
        open.forEach {
            ports.cancelApprovalNotification(it.id)
            executor.resolve(it.action, null)
        }
    }
}
