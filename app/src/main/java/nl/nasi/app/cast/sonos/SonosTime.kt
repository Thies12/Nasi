package nl.nasi.app.cast.sonos

private val CLOCK = Regex("""(\d{1,3}):([0-5]?\d):([0-5]?\d)(?:\.\d+)?""")

/** "0:03:25" in milliseconden; alles wat de speaker anders noemt (NOT_IMPLEMENTED) is 0. */
fun parseClock(text: String): Long {
    val (hours, minutes, seconds) = CLOCK.matchEntire(text.trim())?.destructured ?: return 0
    return (hours.toLong() * 3600 + minutes.toLong() * 60 + seconds.toLong()) * 1000
}

fun formatClock(ms: Long): String {
    val total = ms.coerceAtLeast(0) / 1000
    return "%d:%02d:%02d".format(java.util.Locale.ROOT, total / 3600, total / 60 % 60, total % 60)
}
