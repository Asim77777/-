package com.avshishi.app

import android.app.Application
import com.avshishi.app.ai.GeminiClient
import com.avshishi.app.ai.LocalLlm
import com.avshishi.app.ai.ModelDownloader
import com.avshishi.app.ai.ModelManager
import com.avshishi.app.backup.BackupManager
import com.avshishi.app.data.AppDatabase
import com.avshishi.app.data.AppSettings
import com.avshishi.app.data.AuditLog
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.ChatMessageEntity
import com.avshishi.app.data.MemoryEntity
import com.avshishi.app.data.SecureStore
import com.avshishi.app.data.SettingsRepository
import com.avshishi.app.data.TaskEntity
import com.avshishi.app.reminders.AlarmScheduler
import com.avshishi.app.reminders.ApprovalNotifications
import com.avshishi.app.reminders.Notifications
import com.avshishi.app.ui.chat.toCore
import com.avshishi.app.voice.MicArbiter
import com.avshishi.app.voice.MicUser
import com.avshishi.app.voice.SpeechInput
import com.avshishi.app.voice.Speaker
import com.avshishi.app.voice.WakeNotifications
import com.avshishi.core.agent.ChatTurn
import com.avshishi.core.agent.LlmClient
import com.avshishi.core.agent.Orchestrator
import com.avshishi.core.agent.OrchestratorSettings
import com.avshishi.core.lang.Lang
import com.avshishi.core.memory.MemoryItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** Everything the app needs, built once. */
class AppContainer(private val app: Application) {
    val appContext: android.content.Context get() = app
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val secure = SecureStore(app)
    val db: AppDatabase = AppDatabase.open(app, secure.databaseKey())
    val settingsRepo = SettingsRepository(app)
    /** null until the stored settings are loaded. */
    val settings: StateFlow<AppSettings?> = settingsRepo.flow.stateIn(scope, SharingStarted.Eagerly, null)
    val audit = AuditLog(db.audit())
    val alarms = AlarmScheduler(app)
    val connectivity = Connectivity(app)
    val localLlm = LocalLlm(app)
    val downloader = ModelDownloader(app)
    val models = ModelManager(scope, downloader, settingsRepo, localLlm, audit)
    val gemini = GeminiClient({ secure.geminiApiKey }, { settings.value?.geminiModel.orEmpty() })
    /** Who uses the microphone or the speaker, so the wake-word listener steps aside. */
    val arbiter = MicArbiter()
    val speaker = Speaker(app, arbiter)
    /** The chat screen's recognizer. The voice session after the wake word has its own. */
    val speech by lazy { SpeechInput(app, arbiter, MicUser.CHAT) }

    val orchestrator = Orchestrator(
        clock = { LocalDateTime.now() },
        settings = {
            val s = settings.value ?: AppSettings()
            OrchestratorSettings(s.routerMode, s.autoSaveMemories, s.includeMemoriesInCloud)
        },
    )

    val executor = ActionExecutor(object : ExecutorPorts {
        override suspend fun addTask(task: TaskEntity) = db.tasks().insert(task)
        override suspend fun addMemory(memory: MemoryEntity) = db.memories().insert(memory)
        override suspend fun deleteMemory(id: Long) = db.memories().deleteById(id)
        override fun scheduleReminder(taskId: Long, atMillis: Long, title: String) = alarms.schedule(taskId, atMillis, title)
        override suspend fun audit(type: AuditType, description: String, outcome: AuditOutcome) = this@AppContainer.audit.log(type, description, outcome)
    })

    val assistant = Assistant(orchestrator, executor, object : AssistantPorts {
        override suspend fun saveMessage(fromUser: Boolean, text: String, source: String) {
            db.chat().insert(ChatMessageEntity(fromUser = fromUser, text = text, source = source))
        }
        override suspend fun history(): List<ChatTurn> =
            db.chat().recent(13).reversed().dropLast(1).map { ChatTurn(it.fromUser, it.text) }
        override suspend fun memories(): List<MemoryItem> = db.memories().all().map { it.toCore() }
        override fun localReady() = settings.value?.verifiedModelId != null && localLlm.isModelPresent()
        override val local: LlmClient get() = localLlm
        override val cloud: LlmClient get() = gemini
        override fun online() = connectivity.online.value
        override fun cloudConfigured() = this@AppContainer.cloudConfigured
        override suspend fun audit(type: AuditType, description: String, outcome: AuditOutcome) = this@AppContainer.audit.log(type, description, outcome)
        override fun speakChatReply(text: String) {
            if (settings.value?.speakReplies != false) speaker.speak(text)
        }
        override fun showApprovalNotification(card: ApprovalCardModel) = ApprovalNotifications.show(app, card)
        override fun cancelApprovalNotification(cardId: Long) = ApprovalNotifications.cancel(app, cardId)
    })

    val backup = BackupManager(app.contentResolver, db, settingsRepo, audit) { rescheduleAllReminders() }

    init {
        Notifications.ensureChannel(app)
        ApprovalNotifications.ensureChannel(app)
        WakeNotifications.ensureChannels(app)
        models.restore()
        scope.launch {
            settings.collect { s ->
                s ?: return@collect
                localLlm.backendPreference = s.localBackend
                speaker.pitch = s.ttsPitch
                speaker.rate = s.ttsRate
                speaker.chosenVoices = mapOf(Lang.HE to s.voiceHe, Lang.EN to s.voiceEn, Lang.FR to s.voiceFr)
            }
        }
        scope.launch {
            // Keep the audit log to roughly a year.
            db.audit().deleteOlderThan(System.currentTimeMillis() - 365L * 24 * 3600 * 1000)
        }
    }

    val cloudConfigured: Boolean get() = secure.geminiApiKey != null

    suspend fun rescheduleAllReminders() {
        val now = System.currentTimeMillis()
        db.tasks().withReminders().forEach { t ->
            val at = t.reminderAt ?: return@forEach
            if (at > now) alarms.schedule(t.id, at, t.title)
        }
    }
}
