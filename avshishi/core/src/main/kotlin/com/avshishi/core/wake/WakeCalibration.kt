package com.avshishi.core.wake

/**
 * One pass over the owner's recordings at one threshold, with every candidate spelling active.
 * [clips] holds, for each recording of "אבשישי", the indexes of the spellings that fired.
 * [falseAlarms] counts detections in a recording of ordinary speech without the word.
 */
data class CalibrationRun(val threshold: Float, val clips: List<Set<Int>>, val falseAlarms: Int)

enum class CalibrationProblem { NOT_DETECTED, FALSE_ALARMS }

sealed interface CalibrationOutcome {
    data class Chosen(val spellings: List<String>, val threshold: Float, val caught: Int, val of: Int) : CalibrationOutcome
    data class Failed(val problem: CalibrationProblem) : CalibrationOutcome
}

/** Picks the spellings and threshold that hear the owner, without firing on ordinary speech. */
object WakeCalibration {
    /**
     * [origins] maps a spelling learned from a recording (by transcribing it) to that recording.
     * Such a spelling does not count for its own recording, only for the others: otherwise the
     * test would grade itself.
     */
    fun choose(candidates: List<String>, runs: List<CalibrationRun>, origins: Map<Int, Int> = emptyMap()): CalibrationOutcome {
        val fair = runs.map { r ->
            r.copy(clips = r.clips.mapIndexed { clip, fired -> fired.filter { it in candidates.indices && origins[it] != clip }.toSet() })
        }
        return chooseFrom(candidates, fair)
    }

    private fun chooseFrom(candidates: List<String>, runs: List<CalibrationRun>): CalibrationOutcome {
        fun caught(r: CalibrationRun) = r.clips.count { c -> c.any { it in candidates.indices } }
        // at least three of four recordings
        fun enough(r: CalibrationRun) = r.clips.isNotEmpty() && caught(r) * 4 >= r.clips.size * 3

        val best = runs.filter { enough(it) && it.falseAlarms == 0 }
            .maxWithOrNull(compareBy<CalibrationRun>({ caught(it) }, { it.threshold }))
            ?: return CalibrationOutcome.Failed(
                if (runs.any(::enough)) CalibrationProblem.FALSE_ALARMS else CalibrationProblem.NOT_DETECTED,
            )
        val fired = best.clips.flatten().filter { it in candidates.indices }.toSortedSet()
        return CalibrationOutcome.Chosen(fired.map { candidates[it] }, best.threshold, caught(best), best.clips.size)
    }
}
