package nl.nasi.app.cast

/** Wat een Chromecast (standaardontvanger) meestal kan. Er wordt niets omgezet. */
private val VIDEO = mapOf(
    "mp4" to "video/mp4", "m4v" to "video/mp4", "mov" to "video/mp4",
    "webm" to "video/webm", "mkv" to "video/x-matroska",
)

/** Dit leest Nasi TV zelf ook; een gewone Chromecast niet. */
private val NASI_TV = mapOf(
    "avi" to "video/x-msvideo", "3gp" to "video/3gpp", "ts" to "video/mp2t", "mpg" to "video/mpeg", "mpeg" to "video/mpeg",
    "flv" to "video/x-flv", "mts" to "video/mp2t", "m2ts" to "video/mp2t",
)
private val AUDIO = mapOf(
    "mp3" to "audio/mpeg", "m4a" to "audio/mp4", "aac" to "audio/aac", "flac" to "audio/flac",
    "wav" to "audio/wav", "ogg" to "audio/ogg", "oga" to "audio/ogg", "opus" to "audio/ogg",
)

/** Het type om mee te sturen, of null als de tv dit niet kan afspelen. */
fun castMimeType(name: String, nasiTv: Boolean = false): String? {
    val extension = name.substringAfterLast('.', "").lowercase()
    return VIDEO[extension] ?: AUDIO[extension] ?: NASI_TV[extension].takeIf { nasiTv }
}

/** Wat Sonos zelf kan; Opus en al het andere niet. */
private val SONOS = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "oga")

fun sonosPlays(name: String): Boolean = name.substringAfterLast('.', "").lowercase() in SONOS

/** Welke nummers naar de speaker gaan, waar begonnen wordt en hoeveel er overgeslagen worden. */
data class SonosChoice<T>(val songs: List<T>, val start: Int, val skipped: Int)

/** Begint bij [start], of het eerste nummer daarna dat wel kan; null als er geen enkel nummer kan. */
fun <T> sonosChoice(songs: List<T>, start: Int, name: (T) -> String): SonosChoice<T>? {
    val playable = songs.indices.filter { sonosPlays(name(songs[it])) }
    if (playable.isEmpty()) return null
    val first = playable.indexOfFirst { it >= start }.coerceAtLeast(0)
    return SonosChoice(playable.map { songs[it] }, first, songs.size - playable.size)
}
