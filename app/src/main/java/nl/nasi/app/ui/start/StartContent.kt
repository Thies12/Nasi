package nl.nasi.app.ui.start

import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.library.nextEpisode
import nl.nasi.app.data.library.timeline
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.albumItem
import nl.nasi.app.ui.browse.documentItem
import nl.nasi.app.ui.browse.folderItem
import nl.nasi.app.ui.browse.photoItem
import nl.nasi.app.ui.browse.seriesItem
import nl.nasi.app.ui.browse.songItem
import nl.nasi.app.ui.browse.videoItem
import nl.nasi.app.data.library.Video
import nl.nasi.app.data.library.trackOf
import nl.nasi.app.data.library.cleanTitle
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.shell.Routes
import java.time.Instant
import java.time.ZoneId

private const val ROW = 20
private const val QUICK = 6

/** Een rij op Start; [route] is waar "Alles tonen" heen gaat. */
data class Shelf(val title: String, val items: List<UiItem>, val route: String, val wide: Boolean = false)

data class Hero(val entry: NasEntry, val title: String, val label: String, val progress: Float? = null)

data class StartContent(val hero: Hero?, val quick: List<UiItem>, val shelves: List<Shelf>)

/** Iets wat geopend is als tegel, ook als het (nog) niet in het overzicht staat. */
private fun openedItem(entry: NasEntry): UiItem = when (entry.kind) {
    FileKind.VIDEO -> videoItem(Video(entry, cleanTitle(entry.name).title))
    FileKind.AUDIO -> trackOf(entry, null).let { songItem(it, listOf(entry)) }
    FileKind.IMAGE -> photoItem(timeline(listOf(entry)).single())
    else -> documentItem(entry)
}

/** Kiest wat er op Start staat. Lege rijen vallen weg. */
fun startContent(catalog: Catalog, progress: Progress, account: NasAccount?, now: Long = System.currentTimeMillis()): StartContent {
    val known = (catalog.videos.map { it.entry } + catalog.series.flatMap { s -> s.episodes.map { it.entry } } +
        progress.recent).associateBy { it.path.toUriString() }
    // De laatst bekeken video staat achteraan in de posities.
    val unfinished = progress.positions.keys.reversed().mapNotNull { key ->
        val entry = known[key] ?: return@mapNotNull null
        val position = progress.positions.getValue(key)
        val done = if (position.durationMs > 0) position.positionMs / position.durationMs.toFloat() else null
        openedItem(entry).copy(progress = done)
    }
    val next = catalog.series.mapNotNull { series ->
        val episode = nextEpisode(series, progress.positions.keys, progress.finished) ?: return@mapNotNull null
        videoItem(Video(episode.entry, series.title))
            .copy(subtitle = "Seizoen ${episode.season}, aflevering ${episode.number}")
    }
    val newVideos = (catalog.films + catalog.homeVideos + catalog.otherVideos).sortedByDescending { it.entry.modified }
    val newPhotos = catalog.photos
    val month = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).monthValue
    val shelves = listOf(
        Shelf("Verder kijken", unfinished.take(ROW), Routes.videos(0), wide = true),
        Shelf("Volgende aflevering", next.take(ROW), Routes.videos(1), wide = true),
        Shelf("Nieuwe video's", newVideos.take(ROW).map(::videoItem), Routes.videos(0), wide = true),
        Shelf("Nieuwe foto's", newPhotos.take(ROW).map { photoItem(it) }, Routes.photos(0)),
        Shelf("Albums", catalog.albums.sortedByDescending { it.added }.take(ROW).map(::albumItem), Routes.music(1)),
        Shelf("Series", catalog.series.sortedByDescending { it.added }.take(ROW).map(::seriesItem), Routes.videos(1), wide = true),
        Shelf(
            "Foto's van deze maand",
            newPhotos.asSequence().filter { it.month == month }.take(ROW).map { photoItem(it) }.toList(),
            Routes.photos(0),
        ),
        Shelf(
            "Je mappen",
            catalog.folders.filter { it.path.parent?.isRoot == true }
                // Je eigen mappen eerst.
                .sortedWith(compareBy<NasEntry> { it.path.share != account?.personalShare }.thenBy { it.name.lowercase() })
                .take(ROW).map { folderItem(it, account) },
            Routes.FOLDERS,
        ),
    ).filter { it.items.isNotEmpty() }
    val quick = progress.recent.take(QUICK).map(::openedItem).map { it.copy(key = "quick:" + it.key) }
    return StartContent(hero(catalog, unfinished.firstOrNull()), quick, shelves)
}

private fun hero(catalog: Catalog, unfinished: UiItem?): Hero? {
    val cover = unfinished?.cover
    if (unfinished != null && cover != null) return Hero(cover, unfinished.title, "Verder kijken", unfinished.progress)
    val video = catalog.videos.maxByOrNull { it.entry.modified }
    if (video != null) return Hero(video.entry, video.title, "Nieuwe video")
    val photo = catalog.photos.firstOrNull()?.entry ?: return null
    return Hero(photo, photo.name.substringBeforeLast('.'), "Nieuwe foto")
}
