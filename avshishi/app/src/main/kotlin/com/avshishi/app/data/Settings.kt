package com.avshishi.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.avshishi.core.lang.Lang
import com.avshishi.core.router.RouterMode
import com.avshishi.core.wake.WakeKeywords
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class LocalBackend { AUTO, GPU, CPU }

data class AppSettings(
    val onboardingDone: Boolean = false,
    val routerMode: RouterMode = RouterMode.HYBRID,
    val autoSaveMemories: Boolean = true,
    val includeMemoriesInCloud: Boolean = false,
    val speakReplies: Boolean = true,
    val ttsPitch: Float = 0.85f,
    val ttsRate: Float = 1.0f,
    val voiceHe: String? = null,
    val voiceEn: String? = null,
    val voiceFr: String? = null,
    val listenLang: Lang = Lang.HE,
    /** null = not asked yet; the user decides whether Google's online speech service may be used. */
    val sttAllowNetwork: Boolean? = null,
    val appLockEnabled: Boolean = true,
    val localBackend: LocalBackend = LocalBackend.AUTO,
    val modelId: String = "gemma-4-e2b",
    val modelDownloadId: Long = -1,
    val verifiedModelId: String? = null,
    val geminiModel: String = "",
    val downloadOverMobileData: Boolean = false,
    /** Listen for "אבשישי" in the background (a foreground service with the microphone). */
    val wakeWordEnabled: Boolean = false,
    /** Token spellings chosen by calibration; empty = the built-in defaults. */
    val wakeSpellings: List<String> = emptyList(),
    val wakeThreshold: Float = WakeKeywords.DEFAULT_THRESHOLD,
    val wakeCalibrated: Boolean = false,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object K {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val routerMode = stringPreferencesKey("router_mode")
        val autoSave = booleanPreferencesKey("auto_save_memories")
        val memInCloud = booleanPreferencesKey("include_memories_in_cloud")
        val speak = booleanPreferencesKey("speak_replies")
        val pitch = floatPreferencesKey("tts_pitch")
        val rate = floatPreferencesKey("tts_rate")
        val voiceHe = stringPreferencesKey("voice_he")
        val voiceEn = stringPreferencesKey("voice_en")
        val voiceFr = stringPreferencesKey("voice_fr")
        val listenLang = stringPreferencesKey("listen_lang")
        val sttNet = stringPreferencesKey("stt_allow_network")
        val lock = booleanPreferencesKey("app_lock")
        val backend = stringPreferencesKey("local_backend")
        val modelId = stringPreferencesKey("model_id")
        val downloadId = longPreferencesKey("model_download_id")
        val verified = stringPreferencesKey("verified_model_id")
        val geminiModel = stringPreferencesKey("gemini_model")
        val mobileData = booleanPreferencesKey("download_mobile_data")
        val wake = booleanPreferencesKey("wake_word_enabled")
        val wakeSpellings = stringPreferencesKey("wake_spellings")
        val wakeThreshold = floatPreferencesKey("wake_threshold")
        val wakeCalibrated = booleanPreferencesKey("wake_calibrated")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p -> p.toSettings() }

    private fun Preferences.toSettings() = AppSettings(
        onboardingDone = this[K.onboardingDone] ?: false,
        routerMode = this[K.routerMode]?.let { runCatching { RouterMode.valueOf(it) }.getOrNull() } ?: RouterMode.HYBRID,
        autoSaveMemories = this[K.autoSave] ?: true,
        includeMemoriesInCloud = this[K.memInCloud] ?: false,
        speakReplies = this[K.speak] ?: true,
        ttsPitch = this[K.pitch] ?: 0.85f,
        ttsRate = this[K.rate] ?: 1.0f,
        voiceHe = this[K.voiceHe],
        voiceEn = this[K.voiceEn],
        voiceFr = this[K.voiceFr],
        listenLang = this[K.listenLang]?.let { runCatching { Lang.valueOf(it) }.getOrNull() } ?: Lang.HE,
        sttAllowNetwork = this[K.sttNet]?.toBooleanStrictOrNull(),
        appLockEnabled = this[K.lock] ?: true,
        localBackend = this[K.backend]?.let { runCatching { LocalBackend.valueOf(it) }.getOrNull() } ?: LocalBackend.AUTO,
        modelId = this[K.modelId] ?: "gemma-4-e2b",
        modelDownloadId = this[K.downloadId] ?: -1,
        verifiedModelId = this[K.verified],
        geminiModel = this[K.geminiModel] ?: "",
        downloadOverMobileData = this[K.mobileData] ?: false,
        wakeWordEnabled = this[K.wake] ?: false,
        wakeSpellings = this[K.wakeSpellings]?.let(WakeKeywords::decode).orEmpty(),
        wakeThreshold = this[K.wakeThreshold] ?: WakeKeywords.DEFAULT_THRESHOLD,
        wakeCalibrated = this[K.wakeCalibrated] ?: false,
    )

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p ->
            val s = transform(p.toSettings())
            p[K.onboardingDone] = s.onboardingDone
            p[K.routerMode] = s.routerMode.name
            p[K.autoSave] = s.autoSaveMemories
            p[K.memInCloud] = s.includeMemoriesInCloud
            p[K.speak] = s.speakReplies
            p[K.pitch] = s.ttsPitch
            p[K.rate] = s.ttsRate
            s.voiceHe?.let { p[K.voiceHe] = it } ?: p.remove(K.voiceHe)
            s.voiceEn?.let { p[K.voiceEn] = it } ?: p.remove(K.voiceEn)
            s.voiceFr?.let { p[K.voiceFr] = it } ?: p.remove(K.voiceFr)
            p[K.listenLang] = s.listenLang.name
            s.sttAllowNetwork?.let { p[K.sttNet] = it.toString() } ?: p.remove(K.sttNet)
            p[K.lock] = s.appLockEnabled
            p[K.backend] = s.localBackend.name
            p[K.modelId] = s.modelId
            p[K.downloadId] = s.modelDownloadId
            s.verifiedModelId?.let { p[K.verified] = it } ?: p.remove(K.verified)
            p[K.geminiModel] = s.geminiModel
            p[K.mobileData] = s.downloadOverMobileData
            p[K.wake] = s.wakeWordEnabled
            p[K.wakeSpellings] = WakeKeywords.encode(s.wakeSpellings)
            p[K.wakeThreshold] = s.wakeThreshold
            p[K.wakeCalibrated] = s.wakeCalibrated
        }
    }

    /** Every setting as text, for the encrypted backup. Secrets are never included. */
    fun toBackupMap(s: AppSettings): Map<String, String> = mapOf(
        "router_mode" to s.routerMode.name,
        "auto_save_memories" to s.autoSaveMemories.toString(),
        "include_memories_in_cloud" to s.includeMemoriesInCloud.toString(),
        "speak_replies" to s.speakReplies.toString(),
        "tts_pitch" to s.ttsPitch.toString(),
        "tts_rate" to s.ttsRate.toString(),
        "listen_lang" to s.listenLang.name,
        "app_lock" to s.appLockEnabled.toString(),
        "wake_threshold" to s.wakeThreshold.toString(),
    )

    fun fromBackupMap(base: AppSettings, m: Map<String, String>): AppSettings = base.copy(
        routerMode = m["router_mode"]?.let { runCatching { RouterMode.valueOf(it) }.getOrNull() } ?: base.routerMode,
        autoSaveMemories = m["auto_save_memories"]?.toBooleanStrictOrNull() ?: base.autoSaveMemories,
        includeMemoriesInCloud = m["include_memories_in_cloud"]?.toBooleanStrictOrNull() ?: base.includeMemoriesInCloud,
        speakReplies = m["speak_replies"]?.toBooleanStrictOrNull() ?: base.speakReplies,
        ttsPitch = m["tts_pitch"]?.toFloatOrNull() ?: base.ttsPitch,
        ttsRate = m["tts_rate"]?.toFloatOrNull() ?: base.ttsRate,
        listenLang = m["listen_lang"]?.let { runCatching { Lang.valueOf(it) }.getOrNull() } ?: base.listenLang,
        appLockEnabled = m["app_lock"]?.toBooleanStrictOrNull() ?: base.appLockEnabled,
        wakeThreshold = m["wake_threshold"]?.toFloatOrNull()?.takeIf { it in 0.01f..0.9f } ?: base.wakeThreshold,
    )
}
