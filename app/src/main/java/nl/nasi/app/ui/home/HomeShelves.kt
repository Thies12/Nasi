package nl.nasi.app.ui.home

import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.library.Track
import nl.nasi.app.data.library.isFilmFolder
import nl.nasi.app.data.library.isOwnFile
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NaturalOrder

private const val MORE = "Meer mappen"
private const val LOOSE = "Losse bestanden"

/** De rijen met mappen van één share voor één hoofdscherm; bij Film met [home] die van de thuisvideo's. */
fun homeShelves(catalog: Catalog, share: String, kind: HomeKind, home: Boolean = false): List<FolderShelf> {
    val folders = when (kind) {
        HomeKind.MUSIC -> musicFolders(catalog, share)
        HomeKind.FILM -> filmFolders(catalog, share, home)
        HomeKind.FILES -> fileFolders(catalog, share)
        // Foto's heeft een eigen scherm zonder rijen.
        HomeKind.PHOTOS -> emptyMap()
    }
    val root = NasPath(share)
    return mergeSingles(rowsOf(folders, root), root)
        .map { (folder, paths) -> shelf(folder, paths, folders, kind, catalog.posters) }
        .map { if (home) it.asHome() else it }
        .sortedWith(compareBy<FolderShelf> { it.folder.isRoot }.thenBy(NaturalOrder) { it.title })
}

/** Bij de thuisvideo's zou een rij of kaart die "Films" heet verwarren. */
private fun FolderShelf.asHome(): FolderShelf =
    copy(home = true, title = fromFolder(title), items = items.map { it.copy(title = fromFolder(it.title)) })

private fun fromFolder(title: String): String = if (isFilmFolder(title)) "Uit de map $title" else title

/** Per map de bestanden die er direct in staan. */
private fun byFolder(files: List<NasEntry>, share: String): Map<NasPath, List<NasEntry>> =
    files.filter { it.path.share == share && !it.path.isRoot }.groupBy { it.path.parent!! }

private fun musicFolders(catalog: Catalog, share: String): Map<NasPath, List<NasEntry>> {
    val tracks = catalog.tracks.associateBy { it.entry.path }
    return byFolder(catalog.tracks.map { it.entry }, share).mapValues { (_, files) ->
        files.map { tracks.getValue(it.path) }.sortedWith(discOrder).map { it.entry }
    }
}

private val discOrder = compareBy<Track> { it.disc ?: 1 }
    .thenBy { it.number ?: Int.MAX_VALUE }
    .thenBy(NaturalOrder) { it.entry.name }

/** Alleen de nummers van één map, op volgorde; veel sneller dan alle rijen maken. */
fun songsIn(catalog: Catalog, folder: NasPath): List<NasEntry> =
    catalog.tracks.filter { it.entry.path.parent == folder }.sortedWith(discOrder).map { it.entry }

private fun episodeEntries(catalog: Catalog): List<NasEntry> =
    catalog.series.flatMap { series -> series.episodes.map { it.entry } }

private fun videoEntries(catalog: Catalog): List<NasEntry> = catalog.videos.map { it.entry } + episodeEntries(catalog)

/** Films met series, of juist de thuisvideo's; een map met allebei staat er per bestand in verdeeld. */
private fun filmFolders(catalog: Catalog, share: String, home: Boolean): Map<NasPath, List<NasEntry>> {
    val videos = if (home) catalog.homeVideos.map { it.entry }
    else catalog.films.map { it.entry } + episodeEntries(catalog)
    return byFolder(videos, share).mapValues { (_, files) -> files.sortedWith(compareBy(NaturalOrder) { it.name }) }
}

/** Foto's en documenten; muziek- en filmmappen tellen alleen mee als het vooral bestanden zijn. */
private fun fileFolders(catalog: Catalog, share: String): Map<NasPath, List<NasEntry>> {
    val media = byFolder(catalog.tracks.map { it.entry } + videoEntries(catalog), share)
    val taken = catalog.photos.associate { it.entry.path to it.taken }
    val files = byFolder(catalog.photos.map { it.entry } + catalog.documents, share)
    return files.mapNotNull { (folder, found) ->
        val playing = media[folder]?.size ?: 0
        val kept = if (playing == 0) found else found.filter(::isOwnFile)
        if (kept.isEmpty() || (playing > 0 && kept.size <= playing)) return@mapNotNull null
        val (photos, others) = kept.partition { it.kind == FileKind.IMAGE }
        folder to others.sortedWith(compareBy(NaturalOrder) { it.name }) +
            photos.sortedByDescending { taken[it.path] ?: it.modified }
    }.toMap()
}

/** Welke mappen in welke rij komen; de sleutel is de map van de rij. */
private fun rowsOf(folders: Map<NasPath, List<NasEntry>>, root: NasPath): Map<NasPath, List<NasPath>> {
    val parents = folders.keys.mapNotNullTo(HashSet()) { it.parent }
    return folders.keys.groupBy { folder ->
        when {
            folder.isRoot -> root
            folder in parents -> folder
            else -> folder.parent!!
        }
    }
}

/** Rijen met één map gaan samen onder de map erboven, anders wordt elke artiest een eigen rij. */
private fun mergeSingles(rows: Map<NasPath, List<NasPath>>, root: NasPath): Map<NasPath, List<NasPath>> {
    val merged = LinkedHashMap<NasPath, MutableList<NasPath>>()
    for ((folder, paths) in rows) {
        val above = folder.parent
        val target = if (paths.size > 1 || above == null) folder else above
        merged.getOrPut(if (target.isRoot) root else target) { ArrayList() }.addAll(paths)
    }
    return merged
}

private fun shelf(
    folder: NasPath,
    paths: List<NasPath>,
    folders: Map<NasPath, List<NasEntry>>,
    kind: HomeKind,
    posters: Map<NasPath, NasEntry>,
): FolderShelf {
    // Wat los in de map van de rij staat komt vooraan.
    val items = paths.map { item(it, folder, folders.getValue(it), kind, posters) }
        .sortedWith(compareBy<FolderItem> { it.path != folder }.thenBy(NaturalOrder) { it.title })
    val key = if (folder.isRoot) "meer:${folder.share}" else folder.toUriString()
    return FolderShelf(key, if (folder.isRoot) MORE else folder.name, folder, items)
}

private fun item(
    path: NasPath,
    row: NasPath,
    files: List<NasEntry>,
    kind: HomeKind,
    posters: Map<NasPath, NasEntry>,
): FolderItem {
    val title = when {
        path.isRoot -> LOOSE
        path == row -> "Los in ${path.name}"
        else -> path.name
    }
    // Bij film komt een poster vooraan.
    val poster = if (kind == HomeKind.FILM) files.firstNotNullOfOrNull { posters[it.path] } else null
    val preview = (listOfNotNull(poster) + previewOf(files, kind)).take(3)
    return FolderItem(path, title, files, preview, files.size)
}

/** Bij muziek de hoes, anders drie bestanden verspreid over de map. */
private fun previewOf(files: List<NasEntry>, kind: HomeKind): List<NasEntry> = when {
    kind == HomeKind.MUSIC -> files.take(1)
    files.size <= 3 -> files
    else -> listOf(files.first(), files[files.size / 2], files.last())
}
