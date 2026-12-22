package com.hiitmedaddy.core.model

/** Five zones as a share of max heart rate. Below 50 % counts as zone 1. */
enum class HrZone(val number: Int, val label: String, val lowerPct: Int, val color: Long) {
    Z1(1, "Very light", 50, 0xFF5BB4FF),
    Z2(2, "Light", 60, 0xFF5BD69B),
    Z3(3, "Moderate", 70, 0xFFFFC24A),
    Z4(4, "Hard", 80, 0xFFFF7A1A),
    Z5(5, "Maximum", 90, 0xFFFF5A5F);

    companion object {
        fun forBpm(bpm: Int, maxHr: Int): HrZone {
            if (maxHr <= 0) return Z1
            val pct = bpm * 100.0 / maxHr
            return entries.lastOrNull { pct >= it.lowerPct } ?: Z1
        }
    }
}

const val DEFAULT_AGE = 35

/** Classic 220 − age estimate. */
fun estimatedMaxHr(age: Int): Int = (220 - age.coerceIn(10, 100))

/** Samples further apart than this are treated as a gap (watch off-wrist, sensor dropout). */
const val MAX_SAMPLE_GAP_MS = 10_000L

/** Milliseconds spent in each zone. Each sample counts until the next one, capped at [MAX_SAMPLE_GAP_MS]. */
fun timeInZones(samples: List<HrSample>, maxHr: Int, endMs: Long? = null): Map<HrZone, Long> {
    val result = HrZone.entries.associateWith { 0L }.toMutableMap()
    val sorted = samples.sortedBy { it.timestampMs }
    sorted.forEachIndexed { i, s ->
        val next = sorted.getOrNull(i + 1)?.timestampMs ?: endMs ?: (s.timestampMs + 1000)
        val dt = (next - s.timestampMs).coerceIn(0, MAX_SAMPLE_GAP_MS)
        val zone = HrZone.forBpm(s.bpm, maxHr)
        result[zone] = result.getValue(zone) + dt
    }
    return result
}

data class HrSummary(val avg: Int?, val max: Int?)

fun List<HrSample>.hrSummary(): HrSummary {
    val valid = filter { it.bpm > 0 }
    if (valid.isEmpty()) return HrSummary(null, null)
    return HrSummary(valid.map { it.bpm }.average().toInt(), valid.maxOf { it.bpm })
}
