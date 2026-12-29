package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NaturalOrder

const val VARIOUS_ARTISTS = "Diverse artiesten"
const val UNKNOWN_ARTIST = "Onbekende artiest"

data class Track(
    val entry: NasEntry,
    val title: String,
    val artist: String?,
    val albumArtist: String?,
    val album: String?,
    val number: Int?,
    val disc: Int?,
    val year: Int?,
    val durationMs: Long?,
    /** De map van het album (zonder "CD1" en dergelijke). */
    val albumFolder: NasPath,
)

data class Album(val key: String, val title: String, val artist: String, val year: Int?, val tracks: List<Track>) {
    val cover: NasEntry get() = tracks.first().entry
    val added: Long get() = tracks.maxOf { it.entry.modified }
    /** Alleen als van elk nummer de duur bekend is. */
    val durationMs: Long? get() = tracks.takeIf { all -> all.all { it.durationMs != null } }?.sumOf { it.durationMs!! }
}

data class Artist(val key: String, val name: String, val albums: List<Album>, val tracks: List<Track>) {
    val cover: NasEntry get() = tracks.first().entry
    val added: Long get() = tracks.maxOf { it.entry.modified }
}

private val DISC_FOLDER = Regex("""(?i)^(?:cd|disc|disk|schijf)[ ._-]*(\d{1,2})$""")
private val LEADING_NUMBER = Regex("""^(?:(\d)-)?(\d{1,3})(?:\s*[-.)_]\s*|\s+)(?=\S)""")
/** "CD1", "Disc 2": zo'n map zegt alleen welke schijf het is. */
fun isDiscFolder(name: String): Boolean = DISC_FOLDER.matches(name)

private val GENERIC = setOf("muziek", "music", "audio", "mp3", "liedjes", "downloads", "download", "")

/** Wat niet in de tags staat komt uit de mappen en de naam: Artiest/Album/01 Titel. */
fun trackOf(entry: NasEntry, tags: TrackTags?, shared: (NasPath) -> NasPath = { it }): Track {
    var folder = entry.path.parent!!
    val discFolder = DISC_FOLDER.find(folder.name)?.takeIf { !folder.isRoot }
    if (discFolder != null) folder = folder.parent!!
    val albumName = folder.name.takeIf { !folder.isRoot && normalize(it) !in GENERIC }
    val artistFolder = folder.parent?.takeIf { albumName != null && !it.isRoot && normalize(it.name) !in GENERIC }?.name

    var base = entry.name.substringBeforeLast('.')
    val number = LEADING_NUMBER.find(base)
    if (number != null) base = base.substring(number.range.last + 1)
    var nameArtist: String? = null
    if (" - " in base) {
        nameArtist = base.substringBefore(" - ").trim()
        base = base.substringAfter(" - ").trim()
    }
    fun String?.orNull() = this?.trim()?.takeIf { it.isNotEmpty() }
    return Track(
        entry = entry,
        title = tags?.title.orNull() ?: base,
        artist = tags?.artist.orNull() ?: tags?.albumArtist.orNull() ?: nameArtist ?: artistFolder,
        albumArtist = tags?.albumArtist.orNull(),
        album = tags?.album.orNull() ?: albumName,
        number = tags?.track ?: number?.groupValues?.get(2)?.toInt(),
        disc = tags?.disc ?: discFolder?.groupValues?.get(1)?.toInt() ?: number?.groupValues?.get(1)?.toIntOrNull(),
        year = tags?.year,
        durationMs = tags?.durationMs,
        albumFolder = shared(folder),
    )
}

/**
 * Een album is: wat in dezelfde map zit met dezelfde titel, ook als nog niet van elk nummer de gegevens
 * gelezen zijn. Mappen met dezelfde albumartiest en titel horen ook bij elkaar.
 */
fun albumsOf(tracks: List<Track>): List<Album> = tracks.filter { it.album != null }
    .groupBy { it.albumFolder.toUriString() + "|" + normalize(it.album!!) }
    .values
    .groupBy { songs ->
        val artist = songs.firstNotNullOfOrNull { it.albumArtist }
        if (artist != null) normalize(artist) + "|" + normalize(songs.first().album!!)
        else songs.first().albumFolder.toUriString() + "|" + normalize(songs.first().album!!)
    }
    .values
    .map { folders ->
        val songs = folders.flatten()
        val key = songs.minOf { it.albumFolder.toUriString() } + "|" + normalize(songs.first().album!!)
        key to songs
    }
    .map { (key, songs) ->
        val artists = songs.mapNotNull { it.artist }.distinctBy(::normalize)
        val artist = songs.firstNotNullOfOrNull { it.albumArtist }
            ?: when (artists.size) {
                0 -> UNKNOWN_ARTIST
                1 -> artists[0]
                else -> VARIOUS_ARTISTS
            }
        val ordered = songs.sortedWith(
            compareBy<Track> { it.disc ?: 1 }.thenBy { it.number ?: Int.MAX_VALUE }.thenBy(NaturalOrder) { it.entry.name },
        )
        Album(key, ordered.first().album!!, artist, ordered.firstNotNullOfOrNull { it.year }, ordered)
    }

/** Iedereen die een nummer of album heeft. "Diverse artiesten" is geen artiest. */
fun artistsOf(tracks: List<Track>, albums: List<Album>): List<Artist> {
    val names = LinkedHashMap<String, String>()
    val songs = HashMap<String, LinkedHashSet<Track>>()
    val records = HashMap<String, LinkedHashSet<Album>>()
    fun add(name: String?, track: Track): String? {
        if (name == null || name == VARIOUS_ARTISTS || name == UNKNOWN_ARTIST) return null
        val key = normalize(name).ifEmpty { return null }
        names.getOrPut(key) { name }
        songs.getOrPut(key) { LinkedHashSet() }.add(track)
        return key
    }
    for (track in tracks) {
        add(track.artist, track)
        add(track.albumArtist, track)
    }
    for (album in albums) {
        for (track in album.tracks) {
            for (name in listOf(album.artist, track.artist)) {
                val key = add(name, track) ?: continue
                records.getOrPut(key) { LinkedHashSet() }.add(album)
            }
        }
    }
    return names.map { (key, name) ->
        Artist(key, name, records[key].orEmpty().sortedByDescending { it.year ?: 0 }, songs.getValue(key).toList())
    }
}
