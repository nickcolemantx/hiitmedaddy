package com.hiitmedaddy.core.timer

import com.hiitmedaddy.core.model.IntervalStep
import com.hiitmedaddy.core.model.PhaseType

/**
 * The flat interval list with precomputed offsets. Positions are milliseconds into the planned
 * timeline (0 = start of the first interval, [totalMs] = end of the last).
 */
class WorkoutPlan(intervals: List<IntervalStep>) {

    val intervals: List<IntervalStep> = intervals.filter { it.durationSec > 0 }
    val size: Int get() = intervals.size

    private val offsets: LongArray = LongArray(this.intervals.size + 1).also { arr ->
        this.intervals.forEachIndexed { i, step -> arr[i + 1] = arr[i] + step.durationSec * 1000L }
    }

    val totalMs: Long get() = offsets[size]

    val totalSets: Int = this.intervals.maxOfOrNull { it.set ?: 1 } ?: 1

    private val cyclesPerSet: Map<Int, Int> = this.intervals
        .filter { it.type == PhaseType.WORK }
        .groupingBy { it.set ?: 1 }
        .eachCount()

    fun startOf(index: Int): Long = offsets[index.coerceIn(0, size)]

    fun endOf(index: Int): Long = offsets[(index + 1).coerceIn(0, size)]

    fun durationOf(index: Int): Long = endOf(index) - startOf(index)

    /** Index of the interval running at [positionMs]; [size] once the plan is over. */
    fun indexAt(positionMs: Long): Int {
        if (positionMs >= totalMs) return size
        if (positionMs <= 0) return 0
        var lo = 0
        var hi = size - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (offsets[mid] <= positionMs) lo = mid else hi = mid - 1
        }
        return lo
    }

    fun cyclesInSet(set: Int?): Int = cyclesPerSet[set ?: 1] ?: 0

    operator fun get(index: Int): IntervalStep? = intervals.getOrNull(index)
}
