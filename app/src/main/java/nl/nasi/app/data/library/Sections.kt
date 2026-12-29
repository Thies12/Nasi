package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry

/*
 * Waar een bestand thuishoort, op wat het is en niet op waar het staat. Muziek: nummers. Film: films en series.
 * Foto's: foto's en eigen video's (zie [galleryTimeline]). Bestanden: de rest, in de groepen hieronder.
 */

/** De groepen van Bestanden; de volgorde hier is de volgorde op het scherm. */
enum class FileGroup(val label: String, internal val extensions: Set<String>) {
    BOOKS("Boeken", setOf("epub", "mobi", "azw", "azw3", "fb2", "cbz", "cbr")),
    DOCUMENTS("Documenten", setOf("doc", "docx", "odt", "rtf", "txt", "md", "pages", "html", "htm")),
    PDF("PDF", setOf("pdf")),
    SLIDES("Presentaties", setOf("ppt", "pptx", "odp", "key")),
    SHEETS("Tabellen", setOf("xls", "xlsx", "ods", "csv", "numbers")),
    OTHER("Overig", emptySet()),
}

/** Hulpbestanden bij andere media en resten van programma's. */
private val COMPANIONS = setOf(
    "srt", "sub", "idx", "vtt", "nfo", "ifo", "bup", "thm", "db", "ini", "tmp", "download", "vdj", "cue", "m3u", "log",
)

/** Hoort bij iets anders: niet in Bestanden en niet bij zoeken, wel gewoon in de mappen. */
fun isCompanion(entry: NasEntry): Boolean = entry.path.extension in COMPANIONS

/** Wat in een boekenmap ook als boek telt. */
private val ALSO_BOOK = setOf("pdf", "txt")

private val BY_EXTENSION: Map<String, FileGroup> =
    FileGroup.entries.flatMap { group -> group.extensions.map { it to group } }.toMap()

private fun groupOf(entry: NasEntry, inBookFolder: Boolean): FileGroup {
    val extension = entry.path.extension
    if (inBookFolder && extension in ALSO_BOOK) return FileGroup.BOOKS
    return BY_EXTENSION[extension] ?: FileGroup.OTHER
}

/** De bestanden voor het tabblad Bestanden per groep, zonder lege groepen. */
fun fileGroups(documents: List<NasEntry>): Map<FileGroup, List<NasEntry>> {
    val shown = documents.filterNot(::isCompanion)
    val total = shown.groupingBy { it.path.parent }.eachCount()
    val books = shown.filter { it.path.extension in FileGroup.BOOKS.extensions }.groupingBy { it.path.parent }.eachCount()
    // Een boekenmap: meer dan de helft is een boek.
    val grouped = shown.groupBy { groupOf(it, (books[it.path.parent] ?: 0) * 2 > total.getValue(it.path.parent)) }
    return FileGroup.entries.mapNotNull { group -> grouped[group]?.let { group to it } }.toMap()
}

/** Wat bij Film staat: films en afleveringen. */
fun filmEntries(catalog: Catalog): List<NasEntry> =
    catalog.films.map { it.entry } + catalog.series.flatMap { series -> series.episodes.map { it.entry } }
