package dev.fistraction.ui

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Local wall-clock time, e.g. "10:30 PM", in the device's current time zone. */
fun formatClockTime(instant: Instant): String =
    DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault()).format(instant)

/** "1:02:05" or "42:10". */
fun formatRemaining(duration: Duration): String {
    val total = duration.seconds.coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

/** "02h 34m 17s" or "34m 17s". */
fun formatRemainingLong(duration: Duration): String {
    val total = duration.seconds.coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%02dh %02dm %02ds".format(h, m, s) else "%02dm %02ds".format(m, s)
}

/** "2h 34m left" / "12m left" / "<1m left". */
fun formatLeftShort(duration: Duration): String {
    val mins = duration.toMinutes()
    return when {
        mins >= 60 -> "${mins / 60}h ${mins % 60}m left"
        mins >= 1 -> "${mins}m left"
        else -> "<1m left"
    }
}

fun greeting(now: LocalTime = LocalTime.now()): String = when (now.hour) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Still up?"
}

/** "6h 48m", "48m", "0m". */
fun formatHm(duration: Duration): String {
    val m = duration.toMinutes().coerceAtLeast(0)
    return when {
        m >= 60 -> "${m / 60}h ${m % 60}m"
        else -> "${m}m"
    }
}

fun formatMinutesShort(minutes: Int): String = when {
    minutes % 60 == 0 && minutes >= 60 -> "${minutes / 60}h"
    minutes > 60 -> "${minutes / 60}h ${minutes % 60}m"
    else -> "${minutes}m"
}

fun formatDate(date: java.time.LocalDate): String =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(date)

fun formatDateTime(instant: Instant): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).withZone(ZoneId.systemDefault()).format(instant)
