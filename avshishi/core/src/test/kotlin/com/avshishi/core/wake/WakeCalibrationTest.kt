package com.avshishi.core.wake

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeCalibrationTest {
    private val all = listOf("▁AV SHI SHI", "▁AB SHI SHI", "▁OF SHE SHE")

    private fun run(threshold: Float, falseAlarms: Int, vararg clips: Set<Int>) =
        CalibrationRun(threshold, clips.toList(), falseAlarms)

    @Test fun picksTheStrictestThresholdThatCatchesEveryClipWithoutFalseAlarms() {
        val r = WakeCalibration.choose(all, listOf(
            run(0.35f, 0, setOf(0), emptySet(), emptySet(), setOf(0)),
            run(0.25f, 0, setOf(0), setOf(1), setOf(0), setOf(0)),
            run(0.15f, 0, setOf(0, 1), setOf(1), setOf(0), setOf(0, 2)),
            run(0.08f, 2, setOf(0, 1), setOf(1), setOf(0), setOf(0, 2)),
        ))
        r as CalibrationOutcome.Chosen
        assertEquals(0.25f, r.threshold)
        assertEquals(listOf("▁AV SHI SHI", "▁AB SHI SHI"), r.spellings)
        assertEquals(4, r.caught)
        assertEquals(4, r.of)
    }

    @Test fun threeOfFourIsAcceptedWhenNothingCatchesAll() {
        val r = WakeCalibration.choose(all, listOf(
            run(0.25f, 0, setOf(2), emptySet(), setOf(2), setOf(2)),
            run(0.08f, 1, setOf(2), setOf(2), setOf(2), setOf(2)),
        ))
        r as CalibrationOutcome.Chosen
        assertEquals(0.25f, r.threshold)
        assertEquals(listOf("▁OF SHE SHE"), r.spellings)
        assertEquals(3, r.caught)
    }

    @Test fun falseAlarmsOnOrdinarySpeechRuleARunOut() {
        val r = WakeCalibration.choose(all, listOf(
            run(0.15f, 1, setOf(0), setOf(0), setOf(0), setOf(0)),
        ))
        assertEquals(CalibrationOutcome.Failed(CalibrationProblem.FALSE_ALARMS), r)
    }

    @Test fun tooFewDetectionsIsReportedHonestly() {
        val r = WakeCalibration.choose(all, listOf(
            run(0.08f, 0, setOf(0), emptySet(), emptySet(), emptySet()),
        ))
        assertEquals(CalibrationOutcome.Failed(CalibrationProblem.NOT_DETECTED), r)
    }

    @Test fun nothingToChooseFromFails() {
        assertTrue(WakeCalibration.choose(all, emptyList()) is CalibrationOutcome.Failed)
        assertTrue(WakeCalibration.choose(all, listOf(run(0.25f, 0))) is CalibrationOutcome.Failed)
    }

    @Test fun indexesOutsideTheCandidateListAreIgnored() {
        val r = WakeCalibration.choose(all, listOf(
            run(0.25f, 0, setOf(0, 7), setOf(0), setOf(0), setOf(0)),
        ))
        r as CalibrationOutcome.Chosen
        assertEquals(listOf("▁AV SHI SHI"), r.spellings)
    }

    @Test fun aSpellingLearnedFromARecordingDoesNotCountForThatRecording() {
        val candidates = all + "▁OF SHE SHE"
        // spelling 3 was learned from clip 0 and only fires there: it proves nothing
        val r = WakeCalibration.choose(
            candidates,
            listOf(run(0.25f, 0, setOf(3), setOf(0), setOf(0), emptySet())),
            origins = mapOf(3 to 0),
        )
        assertEquals(CalibrationOutcome.Failed(CalibrationProblem.NOT_DETECTED), r)
    }

    @Test fun aLearnedSpellingThatHearsTheOtherRecordingsIsKept() {
        val candidates = all + "▁OF SHE SHE"
        val r = WakeCalibration.choose(
            candidates,
            listOf(run(0.25f, 0, setOf(3, 0), setOf(3), setOf(3), setOf(3))),
            origins = mapOf(3 to 0),
        )
        r as CalibrationOutcome.Chosen
        assertEquals(4, r.caught)
        assertEquals(listOf("▁AV SHI SHI", "▁OF SHE SHE"), r.spellings)
    }
}
