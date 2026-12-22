package com.hiitmedaddy.core.timer

import com.hiitmedaddy.core.model.PhaseType

/** Something the phone plays a sound for and the watch vibrates for. */
sealed interface Cue {
    /** 3-2-1 before the switch out of interval [index]. */
    data class Countdown(val secondsLeft: Int, val index: Int) : Cue

    /** Interval [index] just started. */
    data class PhaseChange(val index: Int, val type: PhaseType) : Cue

    data object Finished : Cue
}

data class ScheduledCue(val atClockMs: Long, val cue: Cue)

const val COUNTDOWN_SECONDS = 3

/**
 * Cues due in the clock window (fromExclusive, toInclusive], computed exactly from the session's
 * anchor so they land on the second instead of drifting with tick timing.
 *
 * Call this on the session *before* advancing it to [toInclusive]: advancing past the final
 * interval re-anchors the session at its finish point.
 */
fun TimerSession.cuesBetween(
    fromExclusive: Long,
    toInclusive: Long,
    countdown: Boolean = true,
): List<ScheduledCue> {
    if (paused || isFinished || toInclusive <= fromExclusive) return emptyList()
    val out = mutableListOf<ScheduledCue>()
    var j = maxOf(index, plan.indexAt(anchorPositionMs))
    while (j < plan.size) {
        val boundary = anchorClockMs + (plan.endOf(j) - anchorPositionMs)
        if (boundary - COUNTDOWN_SECONDS * 1000L > toInclusive) break
        if (countdown) {
            for (k in COUNTDOWN_SECONDS downTo 1) {
                val at = boundary - k * 1000L
                val position = plan.endOf(j) - k * 1000L
                // Only beep inside the interval itself, and never at the very moment it starts.
                if (position > plan.startOf(j) && position >= anchorPositionMs && at > fromExclusive && at <= toInclusive) {
                    out += ScheduledCue(at, Cue.Countdown(k, j))
                }
            }
        }
        if (boundary > fromExclusive && boundary <= toInclusive) {
            val next = j + 1
            out += if (next < plan.size) {
                ScheduledCue(boundary, Cue.PhaseChange(next, plan.intervals[next].type))
            } else {
                ScheduledCue(boundary, Cue.Finished)
            }
        }
        j++
    }
    return out
}

/** Clock time of the next cue after [now], or null when nothing more is scheduled. */
fun TimerSession.nextCueTime(now: Long, countdown: Boolean = true): Long? {
    if (paused || isFinished) return null
    var j = maxOf(index, plan.indexAt(anchorPositionMs))
    while (j < plan.size) {
        val boundary = anchorClockMs + (plan.endOf(j) - anchorPositionMs)
        if (countdown) {
            for (k in COUNTDOWN_SECONDS downTo 1) {
                val at = boundary - k * 1000L
                val position = plan.endOf(j) - k * 1000L
                if (position > plan.startOf(j) && position >= anchorPositionMs && at > now) return at
            }
        }
        if (boundary > now) return boundary
        j++
    }
    return null
}
