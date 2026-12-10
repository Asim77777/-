package com.avshishi.core.wake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeKeywordsTest {
    private val vocab = WakeKeywords.vocabulary("<blk> 0\n<unk> 1\n▁AV 2\nSHI 3\n▁AB 4\n▁OF 5\nSHE 6\n")

    @Test fun readsTheModelVocabulary() {
        assertEquals(setOf("<blk>", "<unk>", "▁AV", "SHI", "▁AB", "▁OF", "SHE"), vocab)
    }

    @Test fun writesOneLinePerSpellingWithBoostThresholdAndTag() {
        val text = WakeKeywords.keywordsFile(listOf("▁AV SHI SHI", "▁AB SHI SHI"), boost = 2f, threshold = 0.15f)
        assertEquals("▁AV SHI SHI :2.0 #0.15 @AVSHISHI\n▁AB SHI SHI :2.0 #0.15 @AVSHISHI", text)
    }

    @Test fun calibrationLinesAreTaggedPerSpelling() {
        val text = WakeKeywords.keywordsFile(listOf("▁AV SHI SHI", "▁OF SHE SHE"), 1.5f, 0.25f, tagEach = true)
        assertEquals("▁AV SHI SHI :1.5 #0.25 @S0\n▁OF SHE SHE :1.5 #0.25 @S1", text)
        assertEquals(1, WakeKeywords.spellingIndex("S1"))
        assertEquals(null, WakeKeywords.spellingIndex("AVSHISHI"))
    }

    @Test fun unknownTokensAreReportedBecauseTheEngineWouldCrash() {
        assertEquals(listOf("CHI"), WakeKeywords.unknownTokens(listOf("▁AV SHI SHI", "▁AV CHI CHI"), vocab))
        assertTrue(WakeKeywords.usable(listOf("▁AV SHI SHI", "▁AV CHI CHI"), vocab) == listOf("▁AV SHI SHI"))
    }

    @Test fun controlCharactersAndSeparatorsAreNeverPassedOn() {
        // "/" separates keywords for createStream and ':' '#' '@' are options: a token may not smuggle them in.
        assertTrue(WakeKeywords.usable(listOf("▁AV SHI/SHI", "▁AV :9 SHI", " ", "▁AV\nSHI"), vocab).isEmpty())
    }

    @Test fun storedSpellingsRoundTrip() {
        val stored = WakeKeywords.encode(listOf("▁AV SHI SHI", "▁OF SHE SHE"))
        assertEquals(listOf("▁AV SHI SHI", "▁OF SHE SHE"), WakeKeywords.decode(stored))
        assertTrue(WakeKeywords.decode("").isEmpty())
    }

    @Test fun sensitivityLevelsMapToThresholdsAndBack() {
        assertEquals(WakeKeywords.THRESHOLDS.size, WakeKeywords.LEVELS)
        for (level in 1..WakeKeywords.LEVELS) {
            assertEquals(level, WakeKeywords.levelFor(WakeKeywords.thresholdFor(level)))
        }
        // more sensitive = lower threshold
        assertTrue(WakeKeywords.thresholdFor(WakeKeywords.LEVELS) < WakeKeywords.thresholdFor(1))
        assertEquals(1, WakeKeywords.levelFor(0.9f))
        assertEquals(WakeKeywords.LEVELS, WakeKeywords.levelFor(0.01f))
    }

    @Test fun defaultsAreUsable() {
        assertTrue(WakeKeywords.DEFAULT_SPELLINGS.isNotEmpty())
        assertFalse(WakeKeywords.DEFAULT_SPELLINGS.any { it.contains('/') || it.contains('\n') })
        assertTrue(WakeKeywords.DEFAULT_THRESHOLD in WakeKeywords.THRESHOLDS)
    }

    @Test fun aTranscriptBecomesASpellingWhenItIsLongEnoughAndKnown() {
        assertEquals("▁OF SHE SHE", WakeKeywords.fromTranscript(listOf("▁OF", "SHE", "SHE"), vocab))
        // too short: one or two tokens fire on ordinary speech
        assertEquals(null, WakeKeywords.fromTranscript(listOf("▁OF", "SHE"), vocab))
        assertEquals(null, WakeKeywords.fromTranscript(emptyList(), vocab))
        // unknown token
        assertEquals(null, WakeKeywords.fromTranscript(listOf("▁OF", "CHI", "CHI"), vocab))
        // the recognizer reports a word start as a leading space, the keyword file needs "▁"
        assertEquals("▁AV SHI SHI", WakeKeywords.fromTranscript(listOf(" AV", "SHI", "SHI"), vocab))
        assertEquals("▁OF SHE ▁AV", WakeKeywords.fromTranscript(listOf(" OF", "SHE", " AV"), vocab))
        // empty tokens are dropped, trailing spaces ignored
        assertEquals("▁AV SHI SHI", WakeKeywords.fromTranscript(listOf(" AV", "", "SHI ", "SHI"), vocab))
        // far too long to be one word: the recording held more than "אבשישי"
        assertEquals(null, WakeKeywords.fromTranscript(List(13) { "SHI" }, vocab))
    }
}
