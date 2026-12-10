package com.avshishi.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.avshishi.app.AppContainer
import com.avshishi.app.ApprovalCardModel
import com.avshishi.app.Origin
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.ChatMessageEntity
import com.avshishi.app.data.MemoryEntity
import com.avshishi.app.voice.SttState
import com.avshishi.core.lang.Lang
import com.avshishi.core.memory.MemoryItem
import com.avshishi.core.policy.ProposedAction
import com.avshishi.core.router.Target
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ChatViewModel(private val c: AppContainer) : ViewModel() {
    val messages: StateFlow<List<ChatMessageEntity>> =
        c.db.chat().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Shared with the wake-word voice session: a card from a spoken request shows here too. */
    val cards: StateFlow<List<ApprovalCardModel>> = c.assistant.cards
    val thinking: StateFlow<Boolean> = c.assistant.thinking

    private val _target = MutableStateFlow<Target?>(null)
    val target: StateFlow<Target?> = _target.asStateFlow()

    val partial = c.localLlm.partial
    val engine = c.localLlm.state
    val online = c.connectivity.online
    val settings = c.settings
    val stt = c.speech.state
    val download = c.models.state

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
        if (text.isBlank() || thinking.value) return
        c.speaker.stop()
        val override = _target.value
        viewModelScope.launch {
            if (c.assistant.ask(text, Origin.CHAT, override) != null) _target.value = null
        }
    }

    fun approve(card: ApprovalCardModel, edited: ProposedAction? = null) {
        viewModelScope.launch { c.assistant.approve(card.id, edited) }
    }

    fun deny(card: ApprovalCardModel) {
        viewModelScope.launch { c.assistant.deny(card.id) }
    }

    fun newConversation() {
        c.speaker.stop()
        viewModelScope.launch {
            c.assistant.dismissAll()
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
