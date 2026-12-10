package com.avshishi.app.ai

import com.avshishi.app.data.AuditLog
import com.avshishi.app.data.AuditOutcome
import com.avshishi.app.data.AuditType
import com.avshishi.app.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Download, verify and remove on-device models; keeps [LocalLlm] pointed at the verified file. */
class ModelManager(
    private val scope: CoroutineScope,
    private val downloader: ModelDownloader,
    private val settings: SettingsRepository,
    private val llm: LocalLlm,
    private val audit: AuditLog,
) {
    private val _state = MutableStateFlow<DownloadState>(DownloadState.NotStarted)
    val state: StateFlow<DownloadState> = _state.asStateFlow()
    private val _verifyProgress = MutableStateFlow(0f)
    val verifyProgress: StateFlow<Float> = _verifyProgress.asStateFlow()
    private var poller: Job? = null

    /** Called at start-up: restores the ready model or resumes watching a running download. */
    fun restore() = scope.launch {
        val s = settings.flow.first()
        val verified = ModelCatalog.byId(s.verifiedModelId)
        if (verified != null && downloader.modelFile(verified).length() == verified.sizeBytes) {
            llm.modelPath = downloader.modelFile(verified).path
            _state.value = DownloadState.Ready
        } else {
            if (verified != null) settings.update { it.copy(verifiedModelId = null) }
            llm.modelPath = null
            if (s.modelDownloadId >= 0) watch(s.modelDownloadId, ModelCatalog.byId(s.modelId) ?: ModelCatalog.default)
        }
    }

    fun download(spec: ModelSpec) = scope.launch {
        val s = settings.flow.first()
        if (s.modelDownloadId >= 0) downloader.cancel(s.modelDownloadId)
        val id = downloader.start(spec, s.downloadOverMobileData)
        settings.update { it.copy(modelId = spec.id, modelDownloadId = id) }
        audit.log(AuditType.MODEL, "התחלת הורדה: ${spec.displayName} (${spec.license})", AuditOutcome.APPROVED)
        watch(id, spec)
    }

    private fun watch(id: Long, spec: ModelSpec) {
        poller?.cancel()
        poller = scope.launch {
            while (true) {
                when (val st = downloader.query(id)) {
                    null -> { _state.value = DownloadState.NotStarted; settings.update { it.copy(modelDownloadId = -1) }; return@launch }
                    is DownloadState.Running -> _state.value = st
                    is DownloadState.Failed -> {
                        _state.value = st
                        settings.update { it.copy(modelDownloadId = -1) }
                        audit.log(AuditType.MODEL, "ההורדה נכשלה: ${spec.displayName}", AuditOutcome.FAILED)
                        return@launch
                    }
                    else -> {
                        _state.value = DownloadState.Verifying
                        val ok = downloader.verify(spec) { _verifyProgress.value = it }
                        if (ok) {
                            settings.update { it.copy(verifiedModelId = spec.id, modelDownloadId = -1) }
                            llm.unload()
                            llm.modelPath = downloader.modelFile(spec).path
                            _state.value = DownloadState.Ready
                            audit.log(AuditType.MODEL, "המודל ${spec.displayName} הורד ואומת (SHA-256)", AuditOutcome.INFO)
                        } else {
                            settings.update { it.copy(modelDownloadId = -1) }
                            _state.value = DownloadState.Failed("בדיקת התקינות (SHA-256) נכשלה. הקובץ נמחק.")
                            audit.log(AuditType.MODEL, "אימות SHA-256 נכשל: ${spec.displayName}", AuditOutcome.FAILED)
                        }
                        return@launch
                    }
                }
                delay(1000)
            }
        }
    }

    fun cancel() = scope.launch {
        poller?.cancel()
        val s = settings.flow.first()
        downloader.cancel(s.modelDownloadId)
        settings.update { it.copy(modelDownloadId = -1) }
        _state.value = if (llm.modelPath != null) DownloadState.Ready else DownloadState.NotStarted
    }

    fun delete(spec: ModelSpec) = scope.launch {
        llm.unload()
        downloader.delete(spec)
        settings.update { if (it.verifiedModelId == spec.id) it.copy(verifiedModelId = null) else it }
        if (settings.flow.first().verifiedModelId == null) {
            llm.modelPath = null
            _state.value = DownloadState.NotStarted
        }
        audit.log(AuditType.MODEL, "המודל ${spec.displayName} נמחק מהטלפון", AuditOutcome.APPROVED)
    }
}
