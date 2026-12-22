package com.hiitmedaddy.core.timer

import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.PhaseSegment
import com.hiitmedaddy.core.model.PhaseType
import kotlinx.serialization.Serializable

/** One interval as it was actually performed, in device-clock (monotonic) millis. */
data class SegmentRecord(
    val index: Int,
    val startClockMs: Long,
    val endClockMs: Long,
    val skipped: Boolean,
)

/**
 * Everything another device needs to line its timer up with ours. [positionMs] is the position in
 * the plan's timeline, [elapsedMs] the active (unpaused) time so far.
 */
@Serializable
data class SyncSnapshot(
    val index: Int,
    val positionMs: Long,
    val elapsedMs: Long,
    val paused: Boolean,
    val finished: Boolean,
)

/** What the screens show, derived from a [TimerSession] at a given clock time. */
data class TimerState(
    val index: Int,
    val intervalCount: Int,
    val interval: IntervalStep?,
    val nextInterval: IntervalStep?,
    val intervalDurationMs: Long,
    val remainingMs: Long,
    val elapsedMs: Long,
    val positionMs: Long,
    val totalMs: Long,
    val totalRemainingMs: Long,
    val isPaused: Boolean,
    val isFinished: Boolean,
    val endedEarly: Boolean,
    val setNumber: Int,
    val totalSets: Int,
    val cycleNumber: Int?,
    val cyclesInSet: Int,
) {
    /** 0..1, how much of the current interval has passed. */
    val intervalProgress: Float
        get() = if (intervalDurationMs <= 0) 1f
        else (1f - remainingMs.toFloat() / intervalDurationMs).coerceIn(0f, 1f)

    val phase: PhaseType? get() = interval?.type
}

/**
 * The interval engine. Immutable: every operation returns a new session. All times are from a
 * monotonic clock (e.g. `SystemClock.elapsedRealtime()`), so wall-clock changes don't matter.
 *
 * Between events the session either runs (position grows 1:1 with the clock) or is paused
 * (position frozen). Each event re-anchors the position, so the state for any clock time is
 * `anchorPosition + (now - anchorClock)` while running.
 */
data class TimerSession(
    val plan: WorkoutPlan,
    val startClockMs: Long,
    val index: Int,
    val segmentStartClockMs: Long,
    val anchorClockMs: Long,
    val anchorPositionMs: Long,
    val anchorElapsedMs: Long,
    val paused: Boolean,
    val finishedAtClockMs: Long?,
    val endedEarly: Boolean,
    val segments: List<SegmentRecord>,
) {
    val isFinished: Boolean get() = finishedAtClockMs != null

    fun positionAt(now: Long): Long =
        if (paused || isFinished) anchorPositionMs
        else (anchorPositionMs + (now - anchorClockMs).coerceAtLeast(0)).coerceAtMost(plan.totalMs)

    fun elapsedAt(now: Long): Long =
        if (paused || isFinished) anchorElapsedMs
        else anchorElapsedMs + (now - anchorClockMs).coerceAtLeast(0)

    /** Applies the natural interval transitions that happened up to [now]. */
    fun advance(now: Long): TimerSession {
        if (paused || isFinished) return this
        var s = this
        while (s.index < plan.size && s.anchorPositionMs + (now - s.anchorClockMs) >= plan.endOf(s.index)) {
            val t = s.anchorClockMs + (plan.endOf(s.index) - s.anchorPositionMs)
            val closed = s.segments + SegmentRecord(s.index, s.segmentStartClockMs, t, skipped = false)
            val next = s.index + 1
            s = if (next >= plan.size) {
                s.copy(
                    index = plan.size,
                    segments = closed,
                    segmentStartClockMs = t,
                    anchorClockMs = t,
                    anchorPositionMs = plan.totalMs,
                    anchorElapsedMs = s.elapsedAt(t),
                    finishedAtClockMs = t,
                )
            } else {
                s.copy(index = next, segments = closed, segmentStartClockMs = t)
            }
        }
        return s
    }

    fun pause(now: Long): TimerSession {
        val s = advance(now)
        if (s.paused || s.isFinished) return s
        return s.copy(
            paused = true,
            anchorClockMs = now,
            anchorPositionMs = s.positionAt(now),
            anchorElapsedMs = s.elapsedAt(now),
        )
    }

    fun resume(now: Long): TimerSession {
        val s = advance(now)
        if (!s.paused || s.isFinished) return s
        return s.copy(paused = false, anchorClockMs = now)
    }

    fun togglePause(now: Long): TimerSession = if (paused) resume(now) else pause(now)

    /** Jumps to the start of the next interval. Skipping the last one finishes the workout. */
    fun skipForward(now: Long): TimerSession {
        val s = advance(now)
        if (s.isFinished) return s
        return s.jumpTo(s.index + 1, now)
    }

    /**
     * Restarts the current interval, or goes to the previous one if the current interval
     * started less than [RESTART_THRESHOLD_MS] ago.
     */
    fun skipBack(now: Long): TimerSession {
        val s = advance(now)
        if (s.isFinished) return s
        val intoCurrent = s.positionAt(now) - plan.startOf(s.index)
        val target = if (intoCurrent > RESTART_THRESHOLD_MS || s.index == 0) s.index else s.index - 1
        return s.jumpTo(target, now)
    }

    /** Moves to the start of interval [target], closing the current segment as skipped. */
    fun jumpTo(target: Int, now: Long): TimerSession {
        val s = advance(now)
        if (s.isFinished) return s
        val closed = s.closeCurrent(now, skipped = true)
        val elapsed = s.elapsedAt(now)
        if (target >= plan.size) {
            return s.copy(
                index = plan.size,
                segments = closed,
                segmentStartClockMs = now,
                anchorClockMs = now,
                anchorPositionMs = plan.totalMs,
                anchorElapsedMs = elapsed,
                finishedAtClockMs = now,
            )
        }
        val t = target.coerceAtLeast(0)
        return s.copy(
            index = t,
            segments = closed,
            segmentStartClockMs = now,
            anchorClockMs = now,
            anchorPositionMs = plan.startOf(t),
            anchorElapsedMs = elapsed,
        )
    }

    /** Ends the workout early. */
    fun end(now: Long): TimerSession {
        val s = advance(now)
        if (s.isFinished) return s
        return s.copy(
            segments = s.closeCurrent(now, skipped = true),
            index = plan.size,
            segmentStartClockMs = now,
            anchorClockMs = now,
            anchorPositionMs = s.positionAt(now),
            anchorElapsedMs = s.elapsedAt(now),
            finishedAtClockMs = now,
            endedEarly = true,
        )
    }

    fun snapshot(now: Long): SyncSnapshot {
        val s = advance(now)
        return SyncSnapshot(
            index = s.index,
            positionMs = s.positionAt(now),
            elapsedMs = s.elapsedAt(now),
            paused = s.paused,
            finished = s.isFinished,
        )
    }

    /** Lines this session up with a snapshot from the other device. */
    fun resync(now: Long, snap: SyncSnapshot, endedEarly: Boolean = false): TimerSession {
        val s = advance(now)
        if (s.isFinished) return s
        if (snap.finished) {
            return s.copy(
                segments = s.closeCurrent(now, skipped = endedEarly),
                index = plan.size,
                segmentStartClockMs = now,
                anchorClockMs = now,
                anchorPositionMs = snap.positionMs.coerceAtMost(plan.totalMs),
                anchorElapsedMs = snap.elapsedMs,
                finishedAtClockMs = now,
                endedEarly = endedEarly,
            )
        }
        val target = snap.index.coerceIn(0, plan.size - 1)
        val position = snap.positionMs.coerceIn(plan.startOf(target), plan.endOf(target))
        var segments = s.segments
        var segStart = s.segmentStartClockMs
        if (target != s.index) {
            // Running slightly behind the other device is a natural transition, anything else a jump.
            val natural = target == s.index + 1
            segments = s.closeCurrent(now, skipped = !natural)
            segStart = now
        }
        return s.copy(
            index = target,
            segments = segments,
            segmentStartClockMs = segStart,
            anchorClockMs = now,
            anchorPositionMs = position,
            anchorElapsedMs = snap.elapsedMs,
            paused = snap.paused,
        )
    }

    fun stateAt(now: Long): TimerState {
        val s = advance(now)
        val pos = s.positionAt(now)
        val idx = s.index.coerceAtMost(plan.size)
        val interval = plan[idx]
        val set = interval?.set ?: plan.intervals.lastOrNull()?.set ?: 1
        return TimerState(
            index = idx,
            intervalCount = plan.size,
            interval = interval,
            nextInterval = plan[idx + 1],
            intervalDurationMs = if (interval != null) plan.durationOf(idx) else 0,
            remainingMs = if (interval != null) (plan.endOf(idx) - pos).coerceAtLeast(0) else 0,
            elapsedMs = s.elapsedAt(now),
            positionMs = pos,
            totalMs = plan.totalMs,
            totalRemainingMs = if (s.isFinished) 0 else (plan.totalMs - pos).coerceAtLeast(0),
            isPaused = s.paused,
            isFinished = s.isFinished,
            endedEarly = s.endedEarly,
            setNumber = set,
            totalSets = plan.totalSets,
            cycleNumber = interval?.cycle,
            cyclesInSet = plan.cyclesInSet(set),
        )
    }

    /** Performed intervals, closed ones plus the one in progress (if any), in device-clock millis. */
    fun segmentsUpTo(now: Long): List<SegmentRecord> {
        val s = advance(now)
        return if (s.isFinished || s.index >= plan.size) s.segments
        else s.segments + SegmentRecord(s.index, s.segmentStartClockMs, now, skipped = false)
    }

    /** History records, converting device-clock times with [toWallMs]. */
    fun phaseSegments(now: Long, toWallMs: (Long) -> Long): List<PhaseSegment> =
        segmentsUpTo(now).mapNotNull { rec ->
            val step = plan[rec.index] ?: return@mapNotNull null
            PhaseSegment(
                index = rec.index,
                type = step.type,
                name = step.name,
                cycle = step.cycle,
                set = step.set,
                startMs = toWallMs(rec.startClockMs),
                endMs = toWallMs(rec.endClockMs),
                skipped = rec.skipped,
            )
        }

    private fun closeCurrent(now: Long, skipped: Boolean): List<SegmentRecord> {
        if (index >= plan.size || now <= segmentStartClockMs) return segments
        val reachedEnd = positionAt(now) >= plan.endOf(index)
        return segments + SegmentRecord(index, segmentStartClockMs, now, skipped && !reachedEnd)
    }

    companion object {
        /** Skip back within this time restarts the previous interval instead of the current one. */
        const val RESTART_THRESHOLD_MS = 2_000L

        fun start(plan: WorkoutPlan, now: Long, startIndex: Int = 0): TimerSession {
            val first = startIndex.coerceIn(0, plan.size)
            return TimerSession(
                plan = plan,
                startClockMs = now,
                index = first,
                segmentStartClockMs = now,
                anchorClockMs = now,
                anchorPositionMs = plan.startOf(first),
                anchorElapsedMs = 0,
                paused = false,
                finishedAtClockMs = if (plan.size == 0) now else null,
                endedEarly = false,
                segments = emptyList(),
            )
        }

        /** Rebuilds a session on a device that joins a workout already in progress. */
        fun join(plan: WorkoutPlan, now: Long, snap: SyncSnapshot): TimerSession =
            start(plan, now - snap.elapsedMs).let { fresh ->
                val idx = snap.index.coerceIn(0, plan.size)
                fresh.copy(
                    index = idx,
                    segmentStartClockMs = now,
                    anchorClockMs = now,
                    anchorPositionMs = snap.positionMs.coerceIn(0, plan.totalMs),
                    anchorElapsedMs = snap.elapsedMs,
                    paused = snap.paused,
                    finishedAtClockMs = if (snap.finished || idx >= plan.size) now else null,
                )
            }
    }
}
