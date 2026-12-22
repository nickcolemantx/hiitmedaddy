package com.hiitmedaddy.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val zone: ZoneId get() = ZoneId.systemDefault()

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

/** `Today`, `Yesterday`, `Sun` (within the week) or `Dec 12`. */
fun relativeDay(epochMs: Long, today: LocalDate = LocalDate.now(zone)): String {
    val d = epochMs.toLocalDate()
    val days = ChronoUnit.DAYS.between(d, today)
    return when {
        days == 0L -> "Today"
        days == 1L -> "Yesterday"
        days in 2..6 -> d.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        d.year == today.year -> d.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
        else -> d.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
    }
}

/** `Sun, Dec 20 • 7:42 AM` */
fun fullDateTime(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(zone)
        .format(DateTimeFormatter.ofPattern("EEE, MMM d • h:mm a", Locale.getDefault()))

/** `Dec 15 – 21` */
fun dayRange(from: LocalDate, to: LocalDate): String {
    val start = from.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
    val end = if (from.month == to.month) to.dayOfMonth.toString()
    else to.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
    return "$start – $end"
}

fun startOfDayMs(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()
