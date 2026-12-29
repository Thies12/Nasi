package nl.nasi.app.data.library

import nl.nasi.app.data.backup.backupRoot
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

private val COVER_NAMES = setOf("cover", "folder", "front", "back", "poster", "fanart", "thumb")

/** Geen hoes of poster die bij muziek of film hoort. */
fun isOwnFile(entry: NasEntry): Boolean {
    if (entry.kind == FileKind.DOCUMENT) return true
    if (entry.kind != FileKind.IMAGE) return false
    val base = entry.name.substringBeforeLast('.').lowercase()
    return base !in COVER_NAMES && !base.startsWith("albumart")
}

private fun isPoster(entry: NasEntry): Boolean =
    entry.name.substringBeforeLast('.').endsWith("-poster", ignoreCase = true)

/** Een afbeelding met de naam van een hoes of poster; alleen naast muziek of video is het er ook echt een. */
private fun isArtwork(entry: NasEntry): Boolean = isPoster(entry) || !isOwnFile(entry)

/** De mappen met een video erin, ook afleveringen. */
private fun videoFolders(catalog: Catalog): Set<NasPath> {
    val videos = catalog.videos.asSequence().map { it.entry } +
        catalog.series.asSequence().flatMap { series -> series.episodes.asSequence().map { it.entry } }
    return videos.mapNotNullTo(HashSet()) { it.path.parent }
}

/** De muziekmappen: met minstens zoveel nummers als eigen afbeeldingen. */
private fun musicFolders(tracks: Map<NasPath, Int>, photos: List<Photo>): Set<NasPath> {
    val images = HashMap<NasPath, Int>()
    for (photo in photos) {
        val folder = photo.entry.path.parent ?: continue
        if (folder in tracks && !isArtwork(photo.entry)) images.merge(folder, 1, Int::plus)
    }
    return tracks.filter { (folder, count) -> count >= (images[folder] ?: 0) }.keys
}

/**
 * De echte foto's van één gedeelde map (null is alles), nieuwste eerst: niets uit een muziekmap, en geen
 * hoezen of posters die naast muziek of video staan. De tijdlijn en het bladeren gebruiken allebei deze lijst.
 */
fun galleryPhotos(catalog: Catalog, share: String?): List<Photo> {
    val photos = catalog.photos.inShare(share)
    val tracks = catalog.tracks.mapNotNull { it.entry.path.parent }.groupingBy { it }.eachCount()
    val music = musicFolders(tracks, photos)
    val videos = videoFolders(catalog)
    return photos.filter {
        val folder = it.entry.path.parent
        folder !in music && !(isArtwork(it.entry) && (folder in tracks || folder in videos))
    }
}

/** De video's uit de map van de fotoback-up. */
private fun backupVideos(catalog: Catalog, share: String): List<Photo> {
    val inside = backupRoot(share).path + "/"
    val videos = catalog.videos.asSequence().map { it.entry } +
        catalog.series.asSequence().flatMap { series -> series.episodes.asSequence().map { it.entry } }
    return timeline(videos.filter { it.path.share == share && it.path.path.startsWith(inside) }.toList())
}

/** Wat er in de tijdlijn van [share] staat; in je eigen map ([personal]) ook de video's van de fotoback-up. */
fun galleryTimeline(catalog: Catalog, share: String, personal: Boolean): List<Photo> {
    val photos = galleryPhotos(catalog, share)
    if (!personal) return photos
    // Stabiel sorteren: de foto's houden onderling de volgorde van het bladeren.
    return (photos + backupVideos(catalog, share)).sortedByDescending { it.taken }
}
