package com.hiitmedaddy.core.model

/** Per-interval numbers for the workout detail screen. */
data class SegmentStats(
    val segment: PhaseSegment,
    val avgHr: Int?,
    val maxHr: Int?,
    val steps: Int?,
)

fun segmentStats(
    segments: List<PhaseSegment>,
    hrSamples: List<HrSample>,
    stepSamples: List<StepSample>,
): List<SegmentStats> {
    val hr = hrSamples.sortedBy { it.timestampMs }
    val steps = stepSamples.sortedBy { it.timestampMs }
    return segments.sortedBy { it.startMs }.map { seg ->
        val inSeg = hr.filter { it.timestampMs >= seg.startMs && it.timestampMs < seg.endMs }
        val summary = inSeg.hrSummary()
        val stepCount = if (steps.isEmpty()) null else {
            (stepsAt(steps, seg.endMs) - stepsAt(steps, seg.startMs)).coerceAtLeast(0)
        }
        SegmentStats(seg, summary.avg, summary.max, stepCount)
    }
}

/** Cumulative steps at [timeMs], linearly interpolated between samples. */
fun stepsAt(sorted: List<StepSample>, timeMs: Long): Int {
    if (sorted.isEmpty()) return 0
    if (timeMs <= sorted.first().timestampMs) return if (timeMs == sorted.first().timestampMs) sorted.first().cumulativeSteps else 0
    val after = sorted.indexOfFirst { it.timestampMs >= timeMs }
    if (after == -1) return sorted.last().cumulativeSteps
    val a = sorted[after - 1]
    val b = sorted[after]
    val span = (b.timestampMs - a.timestampMs).toDouble()
    if (span <= 0) return b.cumulativeSteps
    val f = (timeMs - a.timestampMs) / span
    return (a.cumulativeSteps + f * (b.cumulativeSteps - a.cumulativeSteps)).toInt()
}

/** Totals for the last-7-days card on the history screen. */
data class PeriodTotals(val workouts: Int, val totalActiveMs: Long, val avgHr: Int?)

fun List<Workout>.periodTotals(): PeriodTotals {
    val hrs = mapNotNull { it.avgHr }
    return PeriodTotals(
        workouts = size,
        totalActiveMs = sumOf { it.activeMs },
        avgHr = if (hrs.isEmpty()) null else hrs.average().toInt(),
    )
}
