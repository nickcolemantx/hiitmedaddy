package com.hiitmedaddy.core.model

import kotlin.math.roundToInt

/** `04:00`, `12:30`, `1:02:05` — used in summary lines. */
fun formatSummaryTime(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

/** `0:20`, `3:24`, `1:02:05` — used for clocks and live times. */
fun formatClock(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** Clock from milliseconds, rounding partial seconds up so a countdown never shows 0 early. */
fun formatClockCeil(ms: Long): String = formatClock(ceilSeconds(ms))

fun ceilSeconds(ms: Long): Int = ((ms.coerceAtLeast(0) + 999) / 1000).toInt()

/**
 * Stepper values: up to 60 s show as seconds (`20s`, or `20` without the suffix),
 * over 60 s as `m:ss`.
 */
fun formatStepperDuration(sec: Int, withSuffix: Boolean = true): String =
    if (sec <= 60) (if (withSuffix) "${sec}s" else "$sec") else formatClock(sec)

/**
 * Parses what the user typed into a duration field: `90`, `1:30`, `90s`, `2m`.
 * Returns null when it can't be read.
 */
fun parseDurationInput(text: String): Int? {
    val t = text.trim().lowercase()
    if (t.isEmpty()) return null
    if (':' in t) {
        val parts = t.split(':')
        if (parts.size != 2) return null
        val m = parts[0].toIntOrNull() ?: return null
        val s = parts[1].toIntOrNull() ?: return null
        if (m < 0 || s !in 0..59) return null
        return m * 60 + s
    }
    return when {
        t.endsWith("s") -> t.dropLast(1).trim().toIntOrNull()
        t.endsWith("m") -> t.dropLast(1).trim().toIntOrNull()?.times(60)
        else -> t.toIntOrNull()
    }?.takeIf { it >= 0 }
}

fun metersToUnit(meters: Double, unit: DistanceUnit): Double = when (unit) {
    DistanceUnit.KM -> meters / 1000.0
    DistanceUnit.MI -> meters / 1609.344
}

/** `0.45` (no unit label). */
fun formatDistance(meters: Double?, unit: DistanceUnit): String =
    if (meters == null) "–" else "%.2f".format(metersToUnit(meters, unit))

fun DistanceUnit.label(): String = when (this) {
    DistanceUnit.KM -> "km"
    DistanceUnit.MI -> "mi"
}

/** `1,180` */
fun formatCount(n: Int?): String = if (n == null) "–" else "%,d".format(n)

fun formatCalories(kcal: Double?): String = if (kcal == null) "–" else kcal.roundToInt().toString()
