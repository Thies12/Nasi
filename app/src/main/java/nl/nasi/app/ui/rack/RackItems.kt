package nl.nasi.app.ui.rack

import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.library.Episode
import nl.nasi.app.data.library.Series
import nl.nasi.app.data.library.Track
import nl.nasi.app.data.library.UNKNOWN_ARTIST
import nl.nasi.app.data.library.VARIOUS_ARTISTS
import nl.nasi.app.data.library.Video
import nl.nasi.app.data.library.isDiscFolder
import nl.nasi.app.data.library.nextEpisode
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NaturalOrder
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.ui.home.FolderItem
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.homeShelves

private const val SERIES_KEY = "serie:"

/**
 * Eén cd of videoband in de bak. [title] is de kop (bij muziek de artiest), [subtitle] de regel eronder (het
 * album) en [detail] wat er nog bij staat. [jump] is waarop je per letter springt.
 */
data class RackItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val cover: NasEntry?,
    val colorPath: NasPath,
    val files: List<NasEntry>,
    val folder: NasPath,
    val jump: String,
    val detail: String = "",
)

/** Alles van één share voor de bak, op volgorde. */
fun rackItems(catalog: Catalog, share: String, kind: HomeKind): List<RackItem> = when (kind) {
    HomeKind.MUSIC -> discs(catalog, share)
    HomeKind.FILM -> (films(catalog, share) + seasons(catalog, share) + homeTapes(catalog, share))
        .sortedWith(compareBy(NaturalOrder) { it.jump })
    HomeKind.FILES -> emptyList()
}

/** Waar Afspelen begint: bij een serie de aflevering waar je bent, anders het eerste bestand. */
fun startOf(item: RackItem, progress: Progress): NasEntry? {
    if (!item.key.startsWith(SERIES_KEY)) return item.files.firstOrNull()
    val season = Series(item.key, item.title, item.files.map { Episode(it, 0, 0, null) })
    return nextEpisode(season, progress.positions.keys, progress.finished)?.entry ?: item.files.firstOrNull()
}

private fun counted(count: Int, one: String, many: String) = if (count == 1) "1 $one" else "$count $many"

private fun discs(catalog: Catalog, share: String): List<RackItem> {
    val tracks = catalog.tracks.associateBy { it.entry.path }
    return homeShelves(catalog, share, HomeKind.MUSIC)
        .flatMap { it.items }
        .map { disc(it, it.files.mapNotNull { file -> tracks[file.path] }) }
        .sortedWith(compareBy<RackItem, String>(NaturalOrder) { it.jump }.thenBy(NaturalOrder) { it.subtitle.ifEmpty { it.title } })
}

private fun disc(item: FolderItem, tracks: List<Track>): RackItem {
    val artist = artistOf(tracks)
    val album = albumTitle(item.path.name, item.title, tracks)
    // Mensen zoeken op artiest; zonder artiest is het album de kop.
    val unknown = artist == UNKNOWN_ARTIST
    return RackItem(
        key = item.path.toUriString(),
        title = if (unknown) album else artist,
        subtitle = if (unknown) "" else album,
        detail = counted(item.count, "nummer", "nummers"),
        cover = item.preview.firstOrNull(),
        colorPath = item.path,
        files = item.files,
        folder = item.path,
        jump = artist,
    )
}

/** De albumtitel als alle nummers dezelfde hebben, met "CD1" erbij voor een schijfmap; anders de mapnaam. */
internal fun albumTitle(folderName: String, folderTitle: String, tracks: List<Track>): String {
    val album = tracks.map { it.album }.distinct().singleOrNull() ?: return folderTitle
    return if (isDiscFolder(folderName) && album != folderName) "$album · $folderName" else album
}

internal fun artistOf(tracks: List<Track>): String {
    tracks.firstNotNullOfOrNull { it.albumArtist }?.let { return it }
    val names = tracks.mapNotNull { it.artist }.distinct()
    return when (names.size) {
        0 -> UNKNOWN_ARTIST
        1 -> names[0]
        else -> VARIOUS_ARTISTS
    }
}

private fun films(catalog: Catalog, share: String): List<RackItem> =
    (catalog.films + catalog.otherVideos).filter { it.entry.path.share == share }.map { film(it, catalog) }

private fun film(video: Video, catalog: Catalog) = RackItem(
    key = "film:${video.entry.path.toUriString()}",
    title = video.title,
    subtitle = video.year?.toString() ?: "Film",
    cover = catalog.posters[video.entry.path] ?: video.entry,
    colorPath = video.entry.path,
    files = listOf(video.entry),
    folder = video.entry.path.parent!!,
    jump = video.title,
)

/** Elk seizoen van een serie is een eigen band. */
private fun seasons(catalog: Catalog, share: String): List<RackItem> = catalog.series.flatMap { series ->
    series.episodes.filter { it.entry.path.share == share }.groupBy { it.season }.map { (season, episodes) ->
        val files = episodes.map { it.entry }
        val first = files.first()
        RackItem(
            key = "$SERIES_KEY${series.key}:$season",
            title = series.title,
            subtitle = "Seizoen $season · ${counted(files.size, "aflevering", "afleveringen")}",
            cover = catalog.posters[first.path] ?: first,
            colorPath = first.path,
            files = files,
            folder = first.path.parent!!,
            jump = series.title,
        )
    }
}

/** Eigen video's: één band per map. */
private fun homeTapes(catalog: Catalog, share: String): List<RackItem> =
    catalog.homeVideos.map { it.entry }.filter { it.path.share == share }.groupBy { it.path.parent!! }
        .map { (folder, found) ->
            val files = found.sortedWith(compareBy(NaturalOrder) { it.name })
            val title = if (folder.isRoot) "Losse video's" else folder.name
            RackItem(
                key = "eigen:${folder.toUriString()}",
                title = title,
                subtitle = counted(files.size, "video", "video's"),
                cover = files.firstNotNullOfOrNull { catalog.posters[it.path] } ?: files.first(),
                colorPath = folder,
                files = files,
                folder = folder,
                jump = title,
            )
        }
