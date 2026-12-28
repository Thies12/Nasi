package nl.nasi.app.data.library

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NaturalOrder

data class Video(val entry: NasEntry, val title: String, val year: Int? = null) {
    val taken: Long by lazy { takenAt(entry) }
}

data class Episode(val entry: NasEntry, val season: Int, val number: Int, val title: String?)

data class Series(val key: String, val title: String, val episodes: List<Episode>) {
    val seasons: Map<Int, List<Episode>> get() = episodes.groupBy { it.season }
    val cover: NasEntry get() = episodes.first().entry
    val added: Long get() = episodes.maxOf { it.entry.modified }
}

/** Alles uit de index, geordend zoals mensen het zoeken. Video's die nergens bij horen staan in [otherVideos]. */
data class Catalog(
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val films: List<Video> = emptyList(),
    val series: List<Series> = emptyList(),
    val homeVideos: List<Video> = emptyList(),
    val otherVideos: List<Video> = emptyList(),
    /** Nieuwste eerst. */
    val photos: List<Photo> = emptyList(),
    val folders: List<NasEntry> = emptyList(),
    val documents: List<NasEntry> = emptyList(),
    /** Per video de poster, als die er is. Posters staan niet tussen de foto's. */
    val posters: Map<NasPath, NasEntry> = emptyMap(),
) {
    val videos: List<Video> by lazy { films + homeVideos + otherVideos }

    /** Houdt de vorige lijsten vast waar niets veranderde, zodat schermen daarvoor niet opnieuw rekenen. */
    fun reusing(old: Catalog): Catalog {
        fun <T> keep(new: T, previous: T) = if (new == previous) previous else new
        return Catalog(
            keep(tracks, old.tracks), keep(albums, old.albums), keep(artists, old.artists), keep(films, old.films),
            keep(series, old.series), keep(homeVideos, old.homeVideos), keep(otherVideos, old.otherVideos),
            keep(photos, old.photos), keep(folders, old.folders), keep(documents, old.documents),
            keep(posters, old.posters),
        )
    }
}

private val FILM_FOLDERS = setOf("films", "film", "movies", "movie", "speelfilms")
private val HOME_FOLDERS = setOf("eigen video s", "eigen videos", "eigen", "camera", "dcim", "telefoon", "gopro", "thuisvideo s")

private enum class Kind { FILM, HOME, OTHER }

private fun kindOf(entry: NasEntry, clean: CleanTitle): Kind {
    val folders = entry.path.path.split('/').dropLast(1).map(::normalize)
    return when {
        isCameraName(entry.name) || folders.any { it in HOME_FOLDERS } -> Kind.HOME
        folders.any { it in FILM_FOLDERS } -> Kind.FILM
        // Een jaartal achter de titel: een gedownloade film.
        clean.year != null -> Kind.FILM
        else -> Kind.OTHER
    }
}

fun buildCatalog(index: MediaIndex?, tags: Map<String, TrackTags>): Catalog {
    if (index == null) return Catalog()
    val tracks = ArrayList<Track>()
    // Nummers uit dezelfde map delen het pad van het album.
    val folders = HashMap<NasPath, NasPath>()
    val videos = HashMap<Kind, MutableList<Video>>()
    val episodes = LinkedHashMap<String, MutableList<Pair<String, Episode>>>()
    val photos = ArrayList<NasEntry>()
    val documents = ArrayList<NasEntry>()
    for (entry in index.items) {
        when (entry.kind) {
            FileKind.AUDIO -> {
                val tag = tags[entry.path.toUriString()]?.takeIf { it.modified == entry.modified && it.size == entry.size }
                tracks.add(trackOf(entry, tag) { folders.getOrPut(it) { it } })
            }
            FileKind.VIDEO -> {
                val episode = parseEpisode(entry.path)
                if (episode != null) {
                    episodes.getOrPut(normalize(episode.series)) { ArrayList() }
                        .add(episode.series to Episode(entry, episode.season, episode.episode, episode.title))
                } else {
                    val clean = cleanTitle(entry.name)
                    val kind = kindOf(entry, clean)
                    val video = if (kind == Kind.HOME) Video(entry, entry.name.substringBeforeLast('.'))
                    else Video(entry, clean.title, clean.year)
                    videos.getOrPut(kind) { ArrayList() }.add(video)
                }
            }
            FileKind.IMAGE -> photos.add(entry)
            else -> documents.add(entry)
        }
    }
    val albums = albumsOf(tracks)
    val allSeries = episodes.map { (key, list) ->
        val ordered = list.map { it.second }
            .sortedWith(compareBy<Episode> { it.season }.thenBy { it.number }.thenBy(NaturalOrder) { it.entry.name })
        Series(key, list.first().first, ordered)
    }
    val posters = findPosters(
        photos,
        (videos[Kind.FILM].orEmpty() + videos[Kind.OTHER].orEmpty()).map { it.entry },
        videos[Kind.HOME].orEmpty().map { it.entry },
        allSeries,
    )
    val used = posters.values.mapTo(HashSet()) { it.path }
    return Catalog(
        tracks = tracks,
        albums = albums,
        artists = artistsOf(tracks, albums),
        films = videos[Kind.FILM].orEmpty(),
        series = allSeries,
        homeVideos = videos[Kind.HOME].orEmpty(),
        otherVideos = videos[Kind.OTHER].orEmpty(),
        photos = timeline(photos.filter { it.path !in used }),
        folders = index.folders,
        documents = documents,
        posters = posters,
    )
}
