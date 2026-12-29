package nl.nasi.app.ui.common

import java.time.Instant
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("kB", "MB", "GB", "TB")
    var value = bytes / 1024.0
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return String.format(DUTCH, if (value >= 100) "%.0f %s" else "%.1f %s", value, units[unit])
}

// DateTimeFormatter mag door meerdere threads tegelijk gebruikt worden.
private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", DUTCH)
private val MONTHS = Month.entries.map { month ->
    month.getDisplayName(TextStyle.FULL_STANDALONE, DUTCH).replaceFirstChar { it.uppercase() }
}

private fun zoned(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())

fun formatDate(millis: Long): String = DATE.format(zoned(millis))

/** "Juli 2026"; [month] is 1 t/m 12. */
fun monthLabel(year: Int, month: Int): String = "${MONTHS[month - 1]} $year"

fun formatMonth(millis: Long): String = zoned(millis).let { monthLabel(it.year, it.monthValue) }

fun formatTime(millis: Long): String {
    val seconds = (millis / 1000).coerceAtLeast(0)
    val tail = String.format(DUTCH, "%02d", seconds % 60)
    if (seconds < 3600) return "${seconds / 60}:$tail"
    return String.format(DUTCH, "%d:%02d:%s", seconds / 3600, seconds / 60 % 60, tail)
}
