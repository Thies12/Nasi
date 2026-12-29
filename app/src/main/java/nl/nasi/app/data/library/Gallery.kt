package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

private val COVER_NAMES = setOf("cover", "folder", "front", "back", "poster", "fanart", "thumb")

/** Een afbeelding met de naam van een hoes of poster; alleen naast muziek of video is het er ook echt een. */
private fun isArtwork(entry: NasEntry): Boolean {
    val base = entry.name.substringBeforeLast('.').lowercase()
    return base in COVER_NAMES || base.startsWith("albumart") || base.endsWith("-poster")
}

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

/** De eigen video's van [share], nieuwste eerst. */
fun galleryVideos(catalog: Catalog, share: String): List<Photo> =
    timeline(catalog.homeVideos.map { it.entry }.filter { it.path.share == share })

/** Wat er in de tijdlijn van [share] staat: de foto's en alle eigen video's. */
fun galleryTimeline(catalog: Catalog, share: String): List<Photo> =
    // Stabiel sorteren: de foto's houden onderling de volgorde van het bladeren.
    (galleryPhotos(catalog, share) + galleryVideos(catalog, share)).sortedByDescending { it.taken }
