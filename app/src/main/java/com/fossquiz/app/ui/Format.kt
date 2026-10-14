package com.fossquiz.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun formatUpdated(epochMillis: Long): String {
    val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (date) {
        today -> "Updated today"
        today.minusDays(1) -> "Updated yesterday"
        else -> "Updated " + date.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    }
}

fun formatSessionTime(epochMillis: Long): String {
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    val date = zdt.toLocalDate()
    val today = LocalDate.now()
    val timeStr = zdt.format(DateTimeFormatter.ofPattern("h:mm a"))
    return when (date) {
        today -> "Today at $timeStr"
        today.minusDays(1) -> "Yesterday at $timeStr"
        else -> zdt.format(DateTimeFormatter.ofPattern("MMM d")) + " at $timeStr"
    }
}

fun formatShortDate(epochMillis: Long): String {
    val zdt = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault())
    return zdt.format(DateTimeFormatter.ofPattern("M/d"))
}

fun formatDuration(millis: Long): String {
    val safe = millis.coerceAtLeast(0)
    val totalSeconds = (safe / 1000).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val tenths = ((safe % 1000) / 100).toInt()
    return if (minutes > 0) "%d:%02d".format(minutes, seconds) else "%d.%ds".format(seconds, tenths)
}

fun normalizeAnswer(value: String): String {
    return value.trim()
        .lowercase()
        .replace('\u2018', '\'')
        .replace('\u2019', '\'')
        .replace('\u201C', '"')
        .replace('\u201D', '"')
        .replace('\u00A0', ' ')
        .replace(Regex("\\s+"), " ")
        .trimEnd('.', ',', ';', ':', '!', '?')
}
