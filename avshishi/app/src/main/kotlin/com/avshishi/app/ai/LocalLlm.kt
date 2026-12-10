package com.avshishi.app.ai

import android.content.Context
import com.avshishi.app.data.LocalBackend
import com.avshishi.core.agent.LlmClient
import com.avshishi.core.agent.LlmRequest
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

sealed interface EngineState {
    data object Idle : EngineState
    data object Loading : EngineState
    data class Ready(val backend: String) : EngineState
    data class Failed(val message: String) : EngineState
}

/**
 * Gemma on the phone through LiteRT-LM. Tries the GPU first (when allowed) and falls back to the
 * CPU. If a GPU start ever crashed the app, the next start goes straight to the CPU.
 */
class LocalLlm(private val context: Context) : LlmClient {
    private val mutex = Mutex()
    private var engine: Engine? = null
    private var loadedPath: String? = null
    private val prefs = context.getSharedPreferences("local_llm", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    val state: StateFlow<EngineState> = _state.asStateFlow()

    /** The text generated so far for the current answer, for live display. */
    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial.asStateFlow()

    @Volatile var modelPath: String? = null
    @Volatile var backendPreference: LocalBackend = LocalBackend.AUTO

    val gpuCrashedBefore: Boolean get() = prefs.getBoolean(GPU_CRASHED, false)

    private suspend fun ensureEngine(): Engine = withContext(Dispatchers.Default) {
        val path = modelPath ?: error("model not downloaded")
        engine?.takeIf { loadedPath == path }?.let { return@withContext it }
        engine?.close()
        engine = null
        _state.value = EngineState.Loading

        // A native GPU crash cannot be caught, so remember that we were trying.
        if (prefs.getBoolean(GPU_ATTEMPT, false)) {
            prefs.edit().putBoolean(GPU_CRASHED, true).putBoolean(GPU_ATTEMPT, false).commit()
        }
        val tryGpu = backendPreference == LocalBackend.GPU ||
            (backendPreference == LocalBackend.AUTO && !gpuCrashedBefore)
        val attempts = buildList { if (tryGpu) add("GPU"); if (backendPreference != LocalBackend.GPU) add("CPU") }
        var last: Throwable? = null
        for (name in attempts) {
            try {
                if (name == "GPU") prefs.edit().putBoolean(GPU_ATTEMPT, true).commit()
                val e = Engine(
                    EngineConfig(
                        modelPath = path,
                        backend = if (name == "GPU") Backend.GPU() else Backend.CPU(),
                        maxNumTokens = 4096,
                        cacheDir = context.cacheDir.path,
                    ),
                )
                e.initialize()
                if (name == "GPU") prefs.edit().putBoolean(GPU_ATTEMPT, false).commit()
                engine = e
                loadedPath = path
                _state.value = EngineState.Ready(name)
                return@withContext e
            } catch (t: Throwable) {
                if (name == "GPU") prefs.edit().putBoolean(GPU_ATTEMPT, false).commit()
                last = t
            }
        }
        _state.value = EngineState.Failed(last?.message ?: "unknown")
        throw last ?: IllegalStateException("no backend")
    }

    /** Loads the model ahead of the first question, so the first answer is faster. */
    suspend fun warmUp() {
        if (modelPath == null) return
        runCatching { mutex.withLock { ensureEngine() } }
    }

    override suspend fun complete(request: LlmRequest): String = mutex.withLock {
        val e = ensureEngine()
        _partial.value = ""
        withContext(Dispatchers.Default) {
            val config = ConversationConfig(
                systemInstruction = Contents.of(request.systemPrompt),
                initialMessages = request.history.takeLast(6).map { if (it.fromUser) Message.user(it.text) else Message.model(it.text) },
                samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7),
                maxOutputToken = 768,
            )
            e.createConversation(config).use { conversation ->
                val sb = StringBuilder()
                // litertlm-android 0.20.x streams with sendMessageAsync (renamed sendMessageStream later).
                conversation.sendMessageAsync(request.userMessage).collect { m ->
                    sb.append(m.toString())
                    _partial.value = sb.toString()
                }
                _partial.value = ""
                sb.toString()
            }
        }
    }

    fun unload() {
        engine?.close()
        engine = null
        loadedPath = null
        _state.value = EngineState.Idle
    }

    fun resetGpuCrashFlag() {
        prefs.edit().putBoolean(GPU_CRASHED, false).putBoolean(GPU_ATTEMPT, false).apply()
    }

    fun isModelPresent(): Boolean = modelPath?.let { File(it).exists() } == true

    private companion object {
        const val GPU_ATTEMPT = "gpu_attempt_in_progress"
        const val GPU_CRASHED = "gpu_crashed"
    }
}
