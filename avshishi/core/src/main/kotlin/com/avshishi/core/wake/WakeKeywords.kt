package com.avshishi.core.wake

/**
 * Keyword lines for the sherpa-onnx keyword spotter that listens for "אבשישי".
 *
 * The model knows no Hebrew, so the word is described by several Latin spellings, each already
 * split into the model's own tokens. A line is "TOKENS :boost #threshold @tag". The native engine
 * stops the whole process if a token is unknown, so every spelling is checked against the model's
 * vocabulary (tokens.txt) before it is used.
 */
object WakeKeywords {
    const val TAG = "AVSHISHI"
    private const val CALIBRATION_TAG = "S"

    /**
     * Token spellings of "Avshishi" for the bundled model, chosen by the CI check in
     * tools/kws-eval (synthetic Hebrew voice, 63 clips, 5.8 min of other speech).
     * "OF SHE SHE" heard the most with the fewest false alarms. "AS SHE SHE" heard a little more
     * but woke three times as often on other speech, so it is left out. The others never woke by
     * mistake. Calibration on the phone narrows these down to the ones that hear the owner.
     */
    val DEFAULT_SPELLINGS: List<String> = listOf(
        "▁OF ▁SHE ▁SHE",
        "▁HAVE ▁SHE ▁SHE",
        "▁A V ▁SHE ▁SHE",
        "▁A V SH ISH I",
    )

    /** Boost 3 heard no more than 2 in the CI check, and woke by mistake more often. */
    const val DEFAULT_BOOST = 2f

    /**
     * Detection thresholds from strict (level 1) to most sensitive. In the CI check, 0.08 heard
     * almost as much as the most sensitive setting without more false alarms.
     */
    val THRESHOLDS: List<Float> = listOf(0.25f, 0.18f, 0.12f, 0.08f, 0.04f)
    val LEVELS: Int get() = THRESHOLDS.size
    const val DEFAULT_THRESHOLD = 0.08f

    fun thresholdFor(level: Int): Float = THRESHOLDS[(level - 1).coerceIn(0, THRESHOLDS.lastIndex)]

    fun levelFor(threshold: Float): Int =
        THRESHOLDS.indices.minBy { kotlin.math.abs(THRESHOLDS[it] - threshold) } + 1

    /** Reads tokens.txt ("token id" per line). */
    fun vocabulary(tokensTxt: String): Set<String> =
        tokensTxt.lineSequence().mapNotNull { it.trim().split(' ', '\t').firstOrNull()?.takeIf(String::isNotEmpty) }.toSet()

    fun unknownTokens(spellings: List<String>, vocabulary: Set<String>): List<String> =
        spellings.flatMap(::tokens).filterNot(vocabulary::contains).distinct()

    /** The spellings that are safe to hand to the engine. */
    fun usable(spellings: List<String>, vocabulary: Set<String>): List<String> = spellings.filter { s ->
        val t = tokens(s)
        t.isNotEmpty() && s.none { it == '/' || it == '\n' || it == '\r' } &&
            t.all { it.first() !in ":#@" && it in vocabulary }
    }

    /**
     * The keywords text: one line per spelling. With [tagEach] every line gets its own tag
     * (S0, S1, ...) so calibration can tell which spelling fired.
     */
    fun keywordsFile(spellings: List<String>, boost: Float, threshold: Float, tagEach: Boolean = false): String =
        spellings.mapIndexed { i, s ->
            val tag = if (tagEach) "$CALIBRATION_TAG$i" else TAG
            "${tokens(s).joinToString(" ")} :$boost #$threshold @$tag"
        }.joinToString("\n")

    fun spellingIndex(tag: String): Int? =
        tag.takeIf { it.startsWith(CALIBRATION_TAG) }?.drop(CALIBRATION_TAG.length)?.toIntOrNull()

    /** Fewer tokens than this fire on ordinary speech; more means the recording held more than one word. */
    private const val WORD_START = "▁"
    const val MIN_TOKENS = 3
    const val MAX_TOKENS = 12

    /**
     * What the model heard when the owner said "אבשישי", as a spelling of its own tokens.
     * Null when it is too short or too long to be the word, or holds an unknown token.
     */
    fun fromTranscript(tokens: List<String>, vocabulary: Set<String>): String? {
        // The recognizer reports a word start as a leading space; tokens.txt spells it "▁".
        val t = tokens.filter(String::isNotBlank).map { if (it.first().isWhitespace()) WORD_START + it.trim() else it.trim() }
        if (t.size !in MIN_TOKENS..MAX_TOKENS) return null
        return t.joinToString(" ").takeIf { usable(listOf(it), vocabulary).isNotEmpty() }
    }

    fun encode(spellings: List<String>): String = spellings.joinToString("\n")
    fun decode(stored: String): List<String> = stored.split('\n').map(String::trim).filter(String::isNotEmpty)

    private fun tokens(spelling: String): List<String> = spelling.trim().split(' ').filter(String::isNotEmpty)
}
