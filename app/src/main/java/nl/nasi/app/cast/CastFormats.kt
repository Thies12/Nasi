package nl.nasi.app.cast

/** Wat een Chromecast (standaardontvanger) meestal kan. Er wordt niets omgezet. */
private val VIDEO = mapOf(
    "mp4" to "video/mp4", "m4v" to "video/mp4", "mov" to "video/mp4",
    "webm" to "video/webm", "mkv" to "video/x-matroska",
)
private val AUDIO = mapOf(
    "mp3" to "audio/mpeg", "m4a" to "audio/mp4", "aac" to "audio/aac", "flac" to "audio/flac",
    "wav" to "audio/wav", "ogg" to "audio/ogg", "oga" to "audio/ogg", "opus" to "audio/ogg",
)

/** Het type om mee te sturen, of null als de tv dit niet kan afspelen. */
fun castMimeType(name: String): String? {
    val extension = name.substringAfterLast('.', "").lowercase()
    return VIDEO[extension] ?: AUDIO[extension]
}
