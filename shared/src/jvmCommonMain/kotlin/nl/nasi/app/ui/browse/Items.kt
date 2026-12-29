package nl.nasi.app.ui.browse

import nl.nasi.app.ui.common.monthLabel
import nl.nasi.app.data.library.Photo
import nl.nasi.app.data.library.Album
import nl.nasi.app.data.library.Artist
import nl.nasi.app.data.library.Series
import nl.nasi.app.data.library.Track
import nl.nasi.app.data.library.UNKNOWN_ARTIST
import nl.nasi.app.data.library.Video
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.common.formatDate
import nl.nasi.app.ui.common.formatSize
import nl.nasi.app.ui.common.formatTime
import nl.nasi.app.ui.shell.Routes

/** "Mijn map / Foto's / Zomer" */
fun location(folder: NasPath, account: NasAccount?): String =
    generateSequence(folder) { it.parent }.toList().reversed().joinToString(" / ") { it.displayName(account) }

private fun counted(count: Int, one: String, many: String) = if (count == 1) "1 $one" else "$count $many"

fun artistItem(artist: Artist) = UiItem(
    key = "artist:${artist.key}",
    title = artist.name,
    subtitle = if (artist.albums.isEmpty()) counted(artist.tracks.size, "nummer", "nummers")
    else counted(artist.albums.size, "album", "albums"),
    cover = artist.cover,
    target = Target.Page(Routes.artist(artist.key)),
    added = artist.added,
    round = true,
    folder = artist.cover.path.parent,
)

fun albumItem(album: Album) = UiItem(
    key = "album:${album.key}",
    title = album.title,
    subtitle = album.artist + (album.year?.let { " · $it" } ?: ""),
    cover = album.cover,
    target = Target.Page(Routes.album(album.key)),
    added = album.added,
    folder = album.tracks.first().albumFolder,
)

/** Voor de lijst met alle albums: op artiest, met het album eronder. */
fun albumByArtistItem(album: Album): UiItem {
    val item = albumItem(album)
    if (album.artist == UNKNOWN_ARTIST) return item.copy(subtitle = album.year?.toString())
    return item.copy(
        title = album.artist,
        subtitle = album.title + (album.year?.let { " · $it" } ?: ""),
        sortTitle = "${album.artist} ${album.title}",
    )
}

/** [queue] is wat er daarna komt; [number] toont het tracknummer in plaats van het album. */
fun songItem(track: Track, queue: List<NasEntry>, number: Boolean = false) = UiItem(
    key = "song:${track.entry.path.toUriString()}",
    title = if (number && track.number != null) "${track.number}. ${track.title}" else track.title,
    subtitle = listOfNotNull(track.artist, track.album.takeIf { !number }, track.durationMs?.let(::formatTime))
        .joinToString(" · "),
    cover = track.entry,
    target = Target.File(track.entry, queue),
    sortTitle = track.entry.name.replaceFirst(Regex("""^[\d\s.\-_)]+(?=\S)"""), ""),
    added = track.entry.modified,
    folder = track.entry.path.parent,
)

fun videoItem(video: Video, poster: NasEntry? = null) = UiItem(
    key = "video:${video.entry.path.toUriString()}",
    title = video.title,
    subtitle = video.year?.toString() ?: formatDate(video.taken),
    cover = video.entry,
    target = Target.File(video.entry),
    added = video.entry.modified,
    folder = video.entry.path.parent,
    picture = poster,
)

fun seriesItem(series: Series, poster: NasEntry? = null) = UiItem(
    key = "series:${series.key}",
    title = series.title,
    subtitle = counted(series.seasons.size, "seizoen", "seizoenen") + " · " +
        counted(series.episodes.size, "aflevering", "afleveringen"),
    cover = series.cover,
    target = Target.Page(Routes.series(series.key)),
    added = series.added,
    folder = series.cover.path.parent,
    picture = poster,
)

/** Maakt elk item pas als het in beeld komt; honderdduizenden tegels tegelijk passen niet in het geheugen. */
private fun <T, R> lazyMap(source: List<T>, make: (T) -> R): List<R> = object : AbstractList<R>() {
    override val size: Int get() = source.size
    override fun get(index: Int): R = make(source[index])
}

/** Met [dated] staat de datum eronder; in de tijdlijn staan er geen namen bij. */
fun photoItem(photo: Photo, origin: Origin = Origin.FOLDER, dated: Boolean = true) = UiItem(
    key = "photo:${photo.entry.path.toUriString()}",
    title = photo.entry.name.substringBeforeLast('.'),
    subtitle = if (dated) formatDate(photo.taken) else null,
    cover = photo.entry,
    target = Target.File(photo.entry, listOf(photo.entry), origin),
    added = photo.taken,
    folder = photo.entry.path.parent,
)

/** De tijdlijn met een kopje per maand. */
fun photoSections(photos: List<Photo>, origin: Origin): List<Section> =
    photos.groupBy { it.year * 100 + it.month }.values.map { month ->
        Section(monthLabel(month[0].year, month[0].month), lazyMap(month) { photoItem(it, origin, dated = false) })
    }

fun folderItem(folder: NasEntry, account: NasAccount?, subtitle: String? = null) = UiItem(
    key = "folder:${folder.path.toUriString()}",
    title = folder.path.displayName(account),
    subtitle = subtitle ?: location(folder.path.parent ?: folder.path, account),
    cover = folder,
    target = Target.Folder(folder.path),
    added = folder.modified,
    folder = folder.path,
)

fun documentItem(document: NasEntry) = UiItem(
    key = "file:${document.path.toUriString()}",
    title = document.name,
    subtitle = "${formatSize(document.size)} · ${formatDate(document.modified)}",
    cover = document,
    target = Target.File(document),
    added = document.modified,
    folder = document.path.parent,
)

/** De mappen waar [files] in staan, met een voorbeeld als plaatje; [preview] is een bestand in de map. */
fun foldersOf(files: List<NasEntry>, account: NasAccount?, one: String, many: String, preview: Boolean = false) =
    files.groupBy { it.path.parent!! }.map { (path, inside) ->
        val item = folderItem(NasEntry(path, true, 0, inside.maxOf { it.modified }), account)
        val count = counted(inside.size, one, many)
        item.copy(
            subtitle = "$count · ${location(path.parent ?: path, account)}",
            cover = if (preview) inside.maxBy { it.modified } else item.cover,
        )
    }
