package nl.nasi.desktop

import java.io.File

/**
 * Alleen deze soorten opent Nasi in een ander programma. Alles daarbuiten (programma's, scripts, snelkoppelingen,
 * webpagina's, documenten met macro's en onbekende soorten) is alleen te downloaden.
 */
private val OPENABLE = setOf(
    "pdf", "doc", "docx", "odt", "rtf", "txt", "md", "csv", "xls", "xlsx", "ods", "ppt", "pptx", "odp",
    "epub", "mobi",
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif", "tif", "tiff",
    "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "wma",
    "mp4", "m4v", "mkv", "avi", "mov", "wmv", "webm", "mpg", "mpeg", "3gp", "ts", "m2ts",
)

/** Oude Office-bestanden kunnen macro's bevatten; het kenmerk "van elders" laat Office ze tegenhouden. */
private val MARKED = setOf("doc", "xls", "ppt", "rtf")

private val RESERVED = Regex("(?i)(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?")

/** Een naam die Windows letterlijk zo bewaart; anders kan "x.exe." of "x.txt:y" iets anders worden. */
fun safeName(name: String): String {
    val clean = name.map { if (it < ' ' || it in "\\/:*?\"<>|") '_' else it }.joinToString("").trimEnd('.', ' ')
    return when {
        clean.isEmpty() -> "bestand"
        RESERVED.matches(clean) -> "_$clean"
        else -> clean
    }
}

fun mayOpen(name: String): Boolean = safeName(name).substringAfterLast('.', "").lowercase() in OPENABLE

fun needsMark(name: String): Boolean = safeName(name).substringAfterLast('.', "").lowercase().let {
    it in MARKED || it !in OPENABLE
}

/** Zegt tegen Windows dat dit bestand van een andere computer komt. */
fun markFromElsewhere(file: File) {
    runCatching { File(file.path + ":Zone.Identifier").writeText("[ZoneTransfer]\r\nZoneId=3\r\n") }
}

/** Een plek in [folder] die nog niet bestaat: "naam (1).ext". */
fun freePlace(folder: File, name: String): File {
    val safe = safeName(name)
    val dot = safe.lastIndexOf('.').takeIf { it > 0 } ?: safe.length
    return generateSequence(0) { it + 1 }
        .map { File(folder, if (it == 0) safe else "${safe.take(dot)} ($it)${safe.drop(dot)}") }
        .first { !it.exists() }
}
