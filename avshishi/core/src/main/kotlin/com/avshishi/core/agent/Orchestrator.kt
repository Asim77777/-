package com.avshishi.core.agent

import com.avshishi.core.intent.Intent
import com.avshishi.core.intent.IntentClassifier
import com.avshishi.core.lang.Lang
import com.avshishi.core.lang.LanguageDetector
import com.avshishi.core.memory.MemoryItem
import com.avshishi.core.memory.MemoryRanker
import com.avshishi.core.policy.PolicyDecision
import com.avshishi.core.policy.PolicyEngine
import com.avshishi.core.policy.ProposedAction
import com.avshishi.core.prompt.PromptBuilder
import com.avshishi.core.router.ModelRouter
import com.avshishi.core.router.Route
import com.avshishi.core.router.RouterInput
import com.avshishi.core.router.RouterMode
import com.avshishi.core.router.Target
import com.avshishi.core.time.DateTimeParser
import kotlinx.coroutines.CancellationException
import java.time.LocalDateTime

data class ChatTurn(val fromUser: Boolean, val text: String)
data class LlmRequest(val systemPrompt: String, val history: List<ChatTurn>, val userMessage: String)

/** A language model, on the phone or in the cloud. */
fun interface LlmClient {
    suspend fun complete(request: LlmRequest): String
}

data class OrchestratorSettings(
    val routerMode: RouterMode = RouterMode.HYBRID,
    val autoSaveMemories: Boolean = true,
    val includeMemoriesInCloud: Boolean = false,
)

data class TurnContext(
    val memories: List<MemoryItem>,
    val history: List<ChatTurn>,
    val localReady: Boolean,
    val online: Boolean,
    val cloudConfigured: Boolean,
    val override: Target? = null,
    val local: LlmClient? = null,
    /**
     * The phone is locked, so whoever is speaking may not be the owner. Only general
     * questions are answered, by the local model, without memories or history.
     */
    val locked: Boolean = false,
)

data class PendingAction(val action: ProposedAction, val decision: PolicyDecision.RequiresApproval)

/** A cloud call that is prepared but waits for the user to approve the exact payload. */
data class CloudRequest(val provider: String, val request: LlmRequest, val lang: Lang)

data class TurnResult(
    val reply: String?,
    val lang: Lang,
    val pending: List<PendingAction> = emptyList(),
    val automatic: List<ProposedAction> = emptyList(),
    val blocked: Boolean = false,
    val route: Route? = null,
    val cloudRequest: CloudRequest? = null,
    val answeredBy: Target? = null,
    val error: Boolean = false,
)

/**
 * The main manager: understands the request, routes it to the right agent (memory, tasks,
 * external actions or conversation), runs every proposal through the policy and returns
 * the reply plus actions that wait for approval. It never performs an action itself.
 */
class Orchestrator(
    private val clock: () -> LocalDateTime,
    private val settings: () -> OrchestratorSettings,
) {
    suspend fun handle(text: String, ctx: TurnContext): TurnResult {
        val lang = LanguageDetector.detect(text)
        val s = settings()
        val policy = PolicyEngine(s.autoSaveMemories)
        val intent = IntentClassifier.classify(text)
        if (ctx.locked) return handleLocked(text, intent, ctx, lang, s, policy)
        return when (intent) {
            is Intent.Forbidden -> TurnResult(Replies.forbidden(lang, intent.target), lang, blocked = true)
            is Intent.Remember -> {
                val action = ProposedAction.SaveMemory(intent.content, explicit = true)
                when (val d = policy.evaluate(action)) {
                    PolicyDecision.Automatic -> TurnResult(Replies.remembered(lang, intent.content), lang, automatic = listOf(action))
                    is PolicyDecision.RequiresApproval -> TurnResult(Replies.confirmMemory(lang), lang, pending = listOf(PendingAction(action, d)))
                    is PolicyDecision.Blocked -> TurnResult(Replies.blocked(lang), lang, blocked = true)
                }
            }
            Intent.CreateTask -> {
                val parsed = DateTimeParser.parse(text, clock())
                val base = parsed?.remainder ?: text
                val title = IntentClassifier.taskTitle(base).ifBlank { base }
                proposal(ProposedAction.CreateTask(title, parsed?.dateTime), policy, lang, Replies.taskProposed(lang))
            }
            is Intent.ExternalAction ->
                proposal(ProposedAction.External(intent.kind, text), policy, lang, Replies.externalSimulated(lang))
            Intent.MemoryQuery -> askModel(text, ctx, lang, s, policy, memoryLimit = 20)
            Intent.Chat -> askModel(text, ctx, lang, s, policy, memoryLimit = 8)
        }
    }

    private suspend fun handleLocked(
        text: String,
        intent: Intent,
        ctx: TurnContext,
        lang: Lang,
        s: OrchestratorSettings,
        policy: PolicyEngine,
    ): TurnResult = when (intent) {
        is Intent.Forbidden -> TurnResult(Replies.forbidden(lang, intent.target), lang, blocked = true)
        Intent.Chat -> {
            val general = ctx.copy(memories = emptyList(), history = emptyList(), override = Target.LOCAL, cloudConfigured = false)
            val r = askModel(text, general, lang, s.copy(routerMode = RouterMode.LOCAL_ONLY), policy, memoryLimit = 0)
            // Nothing personal is created from a locked phone, even as a proposal.
            if (r.pending.isEmpty() && r.automatic.isEmpty()) r
            else r.copy(reply = r.reply?.ifBlank { Replies.locked(lang) }, pending = emptyList(), automatic = emptyList())
        }
        else -> TurnResult(Replies.locked(lang), lang)
    }

    /** Runs an approved cloud request and returns the answer with any new proposals. */
    suspend fun completeWithCloud(cloud: CloudRequest, client: LlmClient): TurnResult {
        val policy = PolicyEngine(settings().autoSaveMemories)
        return callModel(client, cloud.request, cloud.lang, policy, Route.CloudNeedsApproval, Target.CLOUD)
    }

    private fun proposal(action: ProposedAction, policy: PolicyEngine, lang: Lang, reply: String): TurnResult =
        when (val d = policy.evaluate(action)) {
            is PolicyDecision.RequiresApproval -> TurnResult(reply, lang, pending = listOf(PendingAction(action, d)))
            is PolicyDecision.Blocked -> TurnResult(Replies.blocked(lang), lang, blocked = true)
            PolicyDecision.Automatic -> TurnResult(reply, lang, automatic = listOf(action))
        }

    private suspend fun askModel(
        text: String,
        ctx: TurnContext,
        lang: Lang,
        s: OrchestratorSettings,
        policy: PolicyEngine,
        memoryLimit: Int,
    ): TurnResult {
        val route = ModelRouter.route(RouterInput(s.routerMode, ctx.localReady && ctx.local != null, ctx.online, ctx.cloudConfigured, ctx.override))
        val now = clock()
        return when (route) {
            Route.Local -> {
                val memories = MemoryRanker.selectForPrompt(text, ctx.memories, memoryLimit)
                val request = LlmRequest(PromptBuilder.system(now, memories), ctx.history, text)
                callModel(ctx.local!!, request, lang, policy, route, Target.LOCAL)
            }
            Route.CloudNeedsApproval -> {
                val memories = if (s.includeMemoriesInCloud) MemoryRanker.selectForPrompt(text, ctx.memories, memoryLimit) else emptyList()
                // Only the current question (and memories, if the user allowed it) leaves the phone.
                val request = LlmRequest(PromptBuilder.system(now, memories), emptyList(), text)
                val action = ProposedAction.SendToCloud(CLOUD_PROVIDER, text)
                when (val d = policy.evaluate(action)) {
                    is PolicyDecision.RequiresApproval -> TurnResult(
                        Replies.cloudNeedsApproval(lang), lang,
                        pending = listOf(PendingAction(action, d)),
                        route = route,
                        cloudRequest = CloudRequest(CLOUD_PROVIDER, request, lang),
                    )
                    else -> TurnResult(Replies.blocked(lang), lang, blocked = true, route = route)
                }
            }
            is Route.Unavailable -> TurnResult(Replies.unavailable(lang, route.reason), lang, route = route)
        }
    }

    private suspend fun callModel(
        client: LlmClient,
        request: LlmRequest,
        lang: Lang,
        policy: PolicyEngine,
        route: Route,
        target: Target,
    ): TurnResult {
        val raw = try {
            client.complete(request)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return TurnResult(Replies.modelError(lang), lang, route = route, answeredBy = target, error = true)
        }
        val parsed = ActionProposalParser.parse(raw)
        val pending = mutableListOf<PendingAction>()
        val automatic = mutableListOf<ProposedAction>()
        for (a in parsed.actions) {
            when (val d = policy.evaluate(a)) {
                is PolicyDecision.RequiresApproval -> pending += PendingAction(a, d)
                PolicyDecision.Automatic -> automatic += a
                is PolicyDecision.Blocked -> Unit // dropped: the model may not propose blocked actions
            }
        }
        return TurnResult(
            reply = parsed.text.ifBlank { if (pending.isEmpty()) Replies.empty(lang) else "" },
            lang = lang,
            pending = pending,
            automatic = automatic,
            route = route,
            answeredBy = target,
        )
    }

    companion object {
        const val CLOUD_PROVIDER = "Gemini"
    }
}
