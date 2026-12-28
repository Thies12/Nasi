package nl.nasi.app.cast

/** "host:poort" van de testeigenschappen; null als het leeg of onzin is. */
fun parseHostPort(text: String): Pair<String, Int>? {
    val host = text.substringBeforeLast(':', "")
    val port = text.substringAfterLast(':').toIntOrNull()
    return if (host.isEmpty() || port == null || port !in 1..65535) null else host to port
}
