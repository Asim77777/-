package com.avshishi.app.voice

import android.content.Context
import android.util.Log
import com.avshishi.core.wake.CalibrationOutcome
import com.avshishi.core.wake.CalibrationRun
import com.avshishi.core.wake.WakeCalibration
import com.avshishi.core.wake.WakeKeywords
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File

enum class WakeUnavailable {
    /** This build has no wake-word model or native library (a local developer build). */
    NOT_INCLUDED,
    /** The native library could not be loaded on this phone. */
    NATIVE_FAILED,
    /** None of the spellings fit the model's vocabulary. */
    NO_SPELLINGS,
}

class WakeEngineException(val reason: WakeUnavailable, cause: Throwable? = null) : Exception(reason.name, cause)

/**
 * The on-device keyword spotter (sherpa-onnx, open-source). Audio goes in, "AVSHISHI" comes out
 * when the word was said. Nothing is stored or sent anywhere.
 */
class KeywordSpotterEngine(private val context: Context) {
    private val dir = File(context.noBackupFilesDir, "kws")
    private val modelFiles = listOf("encoder.onnx", "decoder.onnx", "joiner.onnx", "tokens.txt")

    val included: Boolean
        get() = runCatching { context.assets.list("kws")?.toSet().orEmpty().containsAll(modelFiles) }.getOrDefault(false)

    /** Copies the model out of the APK once (the engine reads plain files). */
    private fun ensureFiles() = synchronized(FILES_LOCK) {
        if (!included) throw WakeEngineException(WakeUnavailable.NOT_INCLUDED)
        dir.mkdirs()
        val stamp = File(dir, "version")
        val version = context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode.toString()
        if (stamp.isFile && stamp.readText() == version && modelFiles.all { File(dir, it).isFile }) return@synchronized
        modelFiles.forEach { name ->
            val tmp = File(dir, "$name.tmp")
            context.assets.open("kws/$name").use { input -> tmp.outputStream().use { input.copyTo(it) } }
            if (!tmp.renameTo(File(dir, name))) throw WakeEngineException(WakeUnavailable.NOT_INCLUDED)
        }
        stamp.writeText(version)
    }

    fun vocabulary(): Set<String> {
        ensureFiles()
        return WakeKeywords.vocabulary(File(dir, "tokens.txt").readText())
    }

    /** The spellings that are safe for this model: the saved ones, else the built-in ones. */
    fun safeSpellings(saved: List<String>): List<String> {
        val vocab = vocabulary()
        val mine = WakeKeywords.usable(saved, vocab)
        if (mine.isNotEmpty()) return mine
        val defaults = WakeKeywords.usable(WakeKeywords.DEFAULT_SPELLINGS, vocab)
        if (defaults.isEmpty()) {
            Log.e(TAG, "unknown tokens: ${WakeKeywords.unknownTokens(WakeKeywords.DEFAULT_SPELLINGS, vocab)}")
            throw WakeEngineException(WakeUnavailable.NO_SPELLINGS)
        }
        return defaults
    }

    private fun modelConfig() = OnlineModelConfig(
        transducer = OnlineTransducerModelConfig(
            encoder = File(dir, "encoder.onnx").path,
            decoder = File(dir, "decoder.onnx").path,
            joiner = File(dir, "joiner.onnx").path,
        ),
        tokens = File(dir, "tokens.txt").path,
        numThreads = 1,
        provider = "cpu",
        modelType = "zipformer2",
    )

    /** Loading the native library can fail on an unusual phone: that turns the feature off, not the app. */
    private inline fun <T> native(block: () -> T): T = try {
        block()
    } catch (e: UnsatisfiedLinkError) {
        throw WakeEngineException(WakeUnavailable.NATIVE_FAILED, e)
    } catch (e: ExceptionInInitializerError) {
        throw WakeEngineException(WakeUnavailable.NATIVE_FAILED, e)
    } catch (e: NoClassDefFoundError) {
        throw WakeEngineException(WakeUnavailable.NATIVE_FAILED, e)
    }

    private fun spotter(keywordsText: String, name: String, boost: Float, threshold: Float): KeywordSpotter {
        ensureFiles()
        val keywords = File(dir, name).apply { writeText(keywordsText + "\n") }
        val config = KeywordSpotterConfig(
            featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
            modelConfig = modelConfig(),
            maxActivePaths = 4,
            keywordsFile = keywords.path,
            keywordsScore = boost,
            keywordsThreshold = threshold,
            numTrailingBlanks = 1,
        )
        return native { KeywordSpotter(null, config) }
    }

    /** A live detector for the wake-word service. */
    fun detector(savedSpellings: List<String>, threshold: Float): Detector {
        val spellings = safeSpellings(savedSpellings)
        val s = spotter(WakeKeywords.keywordsFile(spellings, WakeKeywords.DEFAULT_BOOST, threshold), "keywords.txt", WakeKeywords.DEFAULT_BOOST, threshold)
        return Detector(s)
    }

    class Detector internal constructor(private val spotter: KeywordSpotter) : AutoCloseable {
        private var stream: OnlineStream = spotter.createStream()

        /** Feeds 16 kHz mono samples in [-1, 1]. Returns the keyword tag when the word was heard. */
        fun feed(samples: FloatArray): String? {
            stream.acceptWaveform(samples, SAMPLE_RATE)
            var hit: String? = null
            while (spotter.isReady(stream)) {
                spotter.decode(stream)
                val k = spotter.getResult(stream).keyword
                if (k.isNotBlank()) {
                    hit = k
                    spotter.reset(stream)
                }
            }
            return hit
        }

        /** Forgets what was heard so far (after a pause, so old audio cannot trigger). */
        fun restart() {
            stream.release()
            stream = spotter.createStream()
        }

        override fun close() {
            stream.release()
            spotter.release()
        }
    }

    /** Every keyword tag heard in a finished recording. */
    private fun spotAll(spotter: KeywordSpotter, audio: FloatArray): List<String> {
        val stream = spotter.createStream()
        val hits = mutableListOf<String>()
        try {
            stream.acceptWaveform(audio, SAMPLE_RATE)
            stream.acceptWaveform(FloatArray(SAMPLE_RATE / 2), SAMPLE_RATE)
            stream.inputFinished()
            while (spotter.isReady(stream)) {
                spotter.decode(stream)
                val k = spotter.getResult(stream).keyword
                if (k.isNotBlank()) {
                    hits += k
                    spotter.reset(stream)
                }
            }
        } finally {
            stream.release()
        }
        return hits
    }

    /**
     * What the model itself hears in each recording, as its own tokens. The same small model
     * that spots the word can also transcribe; its spelling of the owner's "אבשישי" is often a
     * better keyword than any spelling written by hand.
     */
    private fun transcribe(clips: List<FloatArray>): List<List<String>> {
        ensureFiles()
        val config = OnlineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
            modelConfig = modelConfig(),
            enableEndpoint = false,
            decodingMethod = "greedy_search",
        )
        val recognizer = native { OnlineRecognizer(null, config) }
        try {
            return clips.map { clip ->
                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(clip, SAMPLE_RATE)
                    stream.acceptWaveform(FloatArray(SAMPLE_RATE / 2), SAMPLE_RATE)
                    stream.inputFinished()
                    while (recognizer.isReady(stream)) recognizer.decode(stream)
                    recognizer.getResult(stream).tokens.toList()
                } finally {
                    stream.release()
                }
            }
        } finally {
            recognizer.release()
        }
    }

    /**
     * Tries the built-in spellings, plus what the model heard in each of the owner's recordings,
     * at every sensitivity level, on the recordings of "אבשישי" and on a recording of ordinary
     * speech; then picks what heard the owner without false alarms. A spelling learned from one
     * recording only counts for the other recordings. Runs for a few seconds; call it off the main
     * thread. Nothing is kept but the chosen spellings and level.
     */
    fun calibrate(wakeClips: List<FloatArray>, ordinarySpeech: FloatArray): CalibrationOutcome {
        val vocab = vocabulary()
        val candidates = WakeKeywords.usable(WakeKeywords.DEFAULT_SPELLINGS, vocab).toMutableList()
        val origins = mutableMapOf<Int, Int>()
        transcribe(wakeClips).forEachIndexed { clip, tokens ->
            val learned = WakeKeywords.fromTranscript(tokens, vocab) ?: return@forEachIndexed
            if (learned !in candidates) {
                origins[candidates.size] = clip
                candidates += learned
            }
        }
        if (candidates.isEmpty()) throw WakeEngineException(WakeUnavailable.NO_SPELLINGS)
        val runs = WakeKeywords.THRESHOLDS.map { threshold ->
            val text = WakeKeywords.keywordsFile(candidates, WakeKeywords.DEFAULT_BOOST, threshold, tagEach = true)
            val s = spotter(text, "calibration.txt", WakeKeywords.DEFAULT_BOOST, threshold)
            try {
                CalibrationRun(
                    threshold = threshold,
                    clips = wakeClips.map { clip -> spotAll(s, clip).mapNotNull(WakeKeywords::spellingIndex).toSet() },
                    falseAlarms = spotAll(s, ordinarySpeech).size,
                )
            } finally {
                s.release()
            }
        }
        File(dir, "calibration.txt").delete()
        return WakeCalibration.choose(candidates, runs, origins)
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        /** The service and calibration use separate instances but the same files. */
        private val FILES_LOCK = Any()
        private const val TAG = "AvshishiWake"
    }
}
