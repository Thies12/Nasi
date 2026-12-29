package nl.nasi.app.ui.home

import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.library.Track
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NaturalOrder

private const val MORE = "Meer mappen"
private const val LOOSE = "Losse bestanden"

/** De rijen met muziekmappen van één share. */
fun homeShelves(catalog: Catalog, share: String): List<FolderShelf> {
    val folders = musicFolders(catalog, share)
    val root = NasPath(share)
    return mergeSingles(rowsOf(folders, root), root)
        .map { (folder, paths) -> shelf(folder, paths, folders) }
        .sortedWith(compareBy<FolderShelf> { it.folder.isRoot }.thenBy(NaturalOrder) { it.title })
}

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

private fun shelf(folder: NasPath, paths: List<NasPath>, folders: Map<NasPath, List<NasEntry>>): FolderShelf {
    // Wat los in de map van de rij staat komt vooraan.
    val items = paths.map { item(it, folder, folders.getValue(it)) }
        .sortedWith(compareBy<FolderItem> { it.path != folder }.thenBy(NaturalOrder) { it.title })
    val key = if (folder.isRoot) "meer:${folder.share}" else folder.toUriString()
    return FolderShelf(key, if (folder.isRoot) MORE else folder.name, folder, items)
}

private fun item(path: NasPath, row: NasPath, files: List<NasEntry>): FolderItem {
    val title = when {
        path.isRoot -> LOOSE
        path == row -> "Los in ${path.name}"
        else -> path.name
    }
    // Bij muziek is de hoes genoeg.
    return FolderItem(path, title, files, files.take(1), files.size)
}
