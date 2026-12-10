package com.avshishi.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avshishi.app.AppContainer
import com.avshishi.app.ExecutionResult
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.ChatMessageEntity
import com.avshishi.app.data.MemoryEntity
import com.avshishi.app.voice.SttState
import com.avshishi.core.agent.ChatTurn
import com.avshishi.core.agent.CloudRequest
import com.avshishi.core.agent.TurnContext
import com.avshishi.core.agent.TurnResult
import com.avshishi.core.lang.Lang
import com.avshishi.core.memory.MemoryItem
import com.avshishi.core.policy.ProposedAction
import com.avshishi.core.policy.UserResponse
import com.avshishi.core.router.Target
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ApprovalCardModel(
    val id: Long,
    val action: ProposedAction,
    val simulated: Boolean,
    val cloud: CloudRequest?,
)

class ChatViewModel(private val c: AppContainer) : ViewModel() {
    val messages: StateFlow<List<ChatMessageEntity>> =
        c.db.chat().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _cards = MutableStateFlow<List<ApprovalCardModel>>(emptyList())
    val cards: StateFlow<List<ApprovalCardModel>> = _cards.asStateFlow()

    private val _thinking = MutableStateFlow(false)
    val thinking: StateFlow<Boolean> = _thinking.asStateFlow()

    private val _target = MutableStateFlow<Target?>(null)
    val target: StateFlow<Target?> = _target.asStateFlow()

    val partial = c.localLlm.partial
    val engine = c.localLlm.state
    val online = c.connectivity.online
    val settings = c.settings
    val stt = c.speech.state
    val download = c.models.state

    private var nextCardId = 1L

    init {
        viewModelScope.launch {
            c.speech.state.collect { s ->
                if (s is SttState.Final) {
                    c.speech.reset()
                    send(s.text)
                }
            }
        }
    }

    val cloudConfigured: Boolean get() = c.cloudConfigured

    fun setTarget(t: Target?) { _target.value = t }

    fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty() || _thinking.value) return
        c.speaker.stop()
        viewModelScope.launch {
            c.db.chat().insert(ChatMessageEntity(fromUser = true, text = t))
            _thinking.value = true
            try {
                val history = c.db.chat().recent(13).reversed().dropLast(1).map { ChatTurn(it.fromUser, it.text) }
                val memories = c.db.memories().all().map { it.toCore() }
                val s = c.settings.value
                val ctx = TurnContext(
                    memories = memories,
                    history = history,
                    localReady = s?.verifiedModelId != null && c.localLlm.isModelPresent(),
                    online = c.connectivity.online.value,
                    cloudConfigured = c.cloudConfigured,
                    override = _target.value,
                    local = c.localLlm,
                )
                val result = c.orchestrator.handle(t, ctx)
                _target.value = null
                handle(result, t)
            } finally {
                _thinking.value = false
            }
        }
    }

    private suspend fun handle(r: TurnResult, userText: String) {
        r.automatic.forEach { c.executor.automatic(it) }
        if (r.blocked) c.audit.log(AuditType.BLOCKED, "בקשה נחסמה: $userText", AuditOutcome.BLOCKED)
        if (r.error) c.audit.log(AuditType.ERROR, "המודל לא הצליח לענות", AuditOutcome.FAILED)
        val source = when (r.answeredBy) { Target.LOCAL -> "local"; Target.CLOUD -> "cloud"; null -> "system" }
        r.reply?.takeIf { it.isNotBlank() }?.let { reply ->
            c.db.chat().insert(ChatMessageEntity(fromUser = false, text = reply, source = source))
            if (c.settings.value?.speakReplies != false) c.speaker.speak(reply)
        }
        if (r.pending.isNotEmpty()) {
            _cards.update { cards ->
                cards + r.pending.map { p ->
                    ApprovalCardModel(
                        id = nextCardId++,
                        action = p.action,
                        simulated = p.decision.simulated,
                        cloud = if (p.action is ProposedAction.SendToCloud) r.cloudRequest else null,
                    )
                }
            }
        }
    }

    fun approve(card: ApprovalCardModel, edited: ProposedAction? = null) {
        _cards.update { it - card }
        viewModelScope.launch {
            when (val res = c.executor.resolve(edited ?: card.action, UserResponse.APPROVE)) {
                ExecutionResult.ProceedToCloud -> card.cloud?.let { cloud ->
                    _thinking.value = true
                    try {
                        handle(c.orchestrator.completeWithCloud(cloud, c.gemini), (card.action as ProposedAction.SendToCloud).payload)
                    } finally {
                        _thinking.value = false
                    }
                }
                is ExecutionResult.Done -> system("✓ ${res.message}")
                is ExecutionResult.Simulated -> system("◌ ${res.message}")
                ExecutionResult.Rejected -> Unit
            }
        }
    }

    fun deny(card: ApprovalCardModel) {
        _cards.update { it - card }
        viewModelScope.launch {
            c.executor.resolve(card.action, UserResponse.DENY)
            system("✗ בוטל. לא בוצע דבר.")
        }
    }

    private suspend fun system(text: String) {
        c.db.chat().insert(ChatMessageEntity(fromUser = false, text = text, source = "status"))
    }

    fun newConversation() {
        val open = _cards.value
        _cards.value = emptyList()
        c.speaker.stop()
        viewModelScope.launch {
            open.forEach { c.executor.resolve(it.action, null) } // unanswered = not approved
            c.db.chat().clear()
        }
    }

    fun listen() {
        c.speaker.stop()
        val s = c.settings.value ?: return
        c.speech.start(s.listenLang, s.sttAllowNetwork)
    }

    fun stopListening() = c.speech.stop()
    fun dismissSttProblem() = c.speech.reset()

    fun setListenLang(lang: Lang) = viewModelScope.launch { c.settingsRepo.update { it.copy(listenLang = lang) } }

    fun allowOnlineSpeech(allow: Boolean, retry: Boolean) {
        viewModelScope.launch {
            c.settingsRepo.update { it.copy(sttAllowNetwork = allow) }
            c.audit.log(
                AuditType.VOICE,
                if (allow) "המשתמש אישר זיהוי דיבור מקוון של Google" else "המשתמש בחר זיהוי דיבור מקומי בלבד",
                if (allow) AuditOutcome.APPROVED else AuditOutcome.DENIED,
            )
            c.speech.reset()
            if (retry && allow) {
                val s = c.settings.value ?: return@launch
                c.speech.start(s.listenLang, true)
            }
        }
    }

    fun downloadLanguagePack(): Boolean {
        val lang = c.settings.value?.listenLang ?: Lang.HE
        c.speech.reset()
        return c.speech.downloadLanguagePack(lang)
    }

    fun stopSpeaking() = c.speaker.stop()

    override fun onCleared() {
        c.speech.stop()
    }
}

fun MemoryEntity.toCore() = MemoryItem(id, content, notebook, category, source, createdAt, confidence, pinned)
