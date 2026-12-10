package com.avshishi.app.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Who else needs the microphone or the speaker, so the wake-word listener steps aside. */
enum class MicUser {
    /** The chat screen's microphone button. */
    CHAT,
    /** A spoken request after "אבשישי". */
    VOICE_SESSION,
    /** Recording the owner's voice to calibrate the wake word. */
    CALIBRATION,
    /** Avshishi is speaking: it must not hear itself say its own name. */
    SPEAKING,
    /** A phone or VoIP call. */
    CALL,
}

/** Shared between the app and the wake-word service. Thread-safe. */
class MicArbiter {
    private val _busy = MutableStateFlow<Set<MicUser>>(emptySet())
    /** Everyone currently using the microphone or speaker. Empty = the wake word may listen. */
    val busy: StateFlow<Set<MicUser>> = _busy.asStateFlow()

    fun set(user: MicUser, active: Boolean) = _busy.update { if (active) it + user else it - user }

    inline fun <T> holding(user: MicUser, block: () -> T): T {
        set(user, true)
        try {
            return block()
        } finally {
            set(user, false)
        }
    }
}
