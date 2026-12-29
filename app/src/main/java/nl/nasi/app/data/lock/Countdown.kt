package nl.nasi.app.data.lock

/** Resterende wachttijd als "0:28"; een begonnen seconde telt mee. */
fun countdownText(millis: Long): String {
    val seconds = (millis + 999) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
