package com.avshishi.app.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** 16 kHz mono microphone audio as floats in [-1, 1]. Kept in memory only, never written to disk. */
class AudioCapture private constructor(private val record: AudioRecord) : AutoCloseable {
    private val shorts = ShortArray(CHUNK)

    /** Blocks for about 100 ms. Returns null if the microphone stopped. */
    fun read(): FloatArray? {
        val n = record.read(shorts, 0, shorts.size)
        if (n <= 0) return null
        return FloatArray(n) { shorts[it] / 32768f }
    }

    override fun close() {
        runCatching { record.stop() }
        record.release()
    }

    companion object {
        const val CHUNK = KeywordSpotterEngine.SAMPLE_RATE / 10

        fun permitted(context: Context) =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        /** Opens the microphone, or returns null if it is not allowed or not available right now. */
        @SuppressLint("MissingPermission") // checked just above
        fun open(context: Context): AudioCapture? {
            if (!permitted(context)) return null
            val min = AudioRecord.getMinBufferSize(KeywordSpotterEngine.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            if (min <= 0) return null
            val r = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    KeywordSpotterEngine.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(min, CHUNK * 2 * 4),
                )
            }.getOrNull() ?: return null
            if (r.state != AudioRecord.STATE_INITIALIZED) {
                r.release()
                return null
            }
            return try {
                r.startRecording()
                if (r.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    r.release()
                    null
                } else {
                    AudioCapture(r)
                }
            } catch (_: IllegalStateException) {
                r.release()
                null
            }
        }

        /** Records [seconds] of audio. Used by calibration. */
        suspend fun recordFor(context: Context, seconds: Float): FloatArray? = withContext(Dispatchers.IO) {
            val cap = open(context) ?: return@withContext null
            cap.use {
                val total = (KeywordSpotterEngine.SAMPLE_RATE * seconds).toInt()
                val out = FloatArray(total)
                var filled = 0
                while (filled < total) {
                    currentCoroutineContext().ensureActive()
                    val chunk = it.read() ?: return@withContext null
                    val n = minOf(chunk.size, total - filled)
                    chunk.copyInto(out, filled, 0, n)
                    filled += n
                }
                out
            }
        }
    }
}
