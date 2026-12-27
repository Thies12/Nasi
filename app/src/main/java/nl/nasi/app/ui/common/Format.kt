package nl.nasi.app.ui.common

import java.text.DateFormat
import java.util.Date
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

fun formatDate(millis: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM, DUTCH).format(Date(millis))

/** "juli 2026" */
fun formatMonth(millis: Long): String =
    java.text.SimpleDateFormat("LLLL yyyy", DUTCH).format(Date(millis))
        .replaceFirstChar { it.uppercase() }

fun formatTime(millis: Long): String {
    val seconds = (millis / 1000).coerceAtLeast(0)
    val tail = String.format(DUTCH, "%02d", seconds % 60)
    if (seconds < 3600) return "${seconds / 60}:$tail"
    return String.format(DUTCH, "%d:%02d:%s", seconds / 3600, seconds / 60 % 60, tail)
}
