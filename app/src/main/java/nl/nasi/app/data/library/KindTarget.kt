package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

/**
 * Waarop de keuze "film of eigen video" wordt vastgelegd. [paths] zijn mappen of losse bestanden; [others] is
 * het aantal andere video's dat mee verhuist.
 */
data class KindTarget(val paths: List<NasPath>, val others: Int)

private fun isInside(path: NasPath, folder: NasPath): Boolean =
    path == folder || (path.share == folder.share && (folder.isRoot || path.path.startsWith(folder.path + "/")))

/** De map van een video; bij een aflevering in een seizoensmap die van de serie. */
private fun homeFolder(video: NasEntry): NasPath {
    val folder = video.path.parent!!
    val above = folder.parent
    val season = above != null && !above.isRoot && seasonOf(folder.name) != null && parseEpisode(video.path) != null
    return if (season) above!! else folder
}

/**
 * Meestal de hele map. Staat de video los in de share of in een filmmap, of is er al eens op het bestand zelf
 * gekozen ([chosen]), dan alleen het bestand: de hele map verhuizen zou alle andere films meenemen.
 */
fun kindTarget(catalog: Catalog, videos: List<NasEntry>, chosen: Set<NasPath> = emptySet()): KindTarget {
    val paths = videos.map { video ->
        val folder = homeFolder(video)
        if (video.path in chosen || folder.isRoot || isFilmFolder(folder.name)) video.path else folder
    }.distinct()
    val own = videos.mapTo(HashSet()) { it.path }
    val all = filmEntries(catalog) + catalog.homeVideos.map { it.entry }
    val others = all.count { video -> video.path !in own && paths.any { isInside(video.path, it) } }
    return KindTarget(paths, others)
}
