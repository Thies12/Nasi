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

/** Alles uit de index, geordend zoals mensen het zoeken. Elke video is een film, een aflevering of een thuisvideo. */
data class Catalog(
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val films: List<Video> = emptyList(),
    val series: List<Series> = emptyList(),
    val homeVideos: List<Video> = emptyList(),
    /** Nieuwste eerst. */
    val photos: List<Photo> = emptyList(),
    val folders: List<NasEntry> = emptyList(),
    val documents: List<NasEntry> = emptyList(),
    /** Per video de poster, als die er is. Posters staan niet tussen de foto's. */
    val posters: Map<NasPath, NasEntry> = emptyMap(),
) {
    val videos: List<Video> by lazy { films + homeVideos }

    /** Houdt de vorige lijsten vast waar niets veranderde, zodat schermen daarvoor niet opnieuw rekenen. */
    fun reusing(old: Catalog): Catalog {
        fun <T> keep(new: T, previous: T) = if (new == previous) previous else new
        return Catalog(
            keep(tracks, old.tracks), keep(albums, old.albums), keep(artists, old.artists), keep(films, old.films),
            keep(series, old.series), keep(homeVideos, old.homeVideos),
            keep(photos, old.photos), keep(folders, old.folders), keep(documents, old.documents),
            keep(posters, old.posters),
        )
    }
}

/** Een video zoals de camera hem noemde; de naam zelf is de titel. */
private fun homeVideo(entry: NasEntry) = Video(entry, entry.name.substringBeforeLast('.'))

private class Videos(val films: List<Video>, val home: List<Video>, val series: List<Series>)

/** De video's verdeeld over films, thuisvideo's en series. */
private fun videosOf(entries: List<NasEntry>, sorter: VideoSorter): Videos {
    val films = ArrayList<Video>()
    val home = ArrayList<Video>()
    val episodes = LinkedHashMap<String, MutableList<Pair<String, Episode>>>()
    for (entry in entries) {
        val episode = parseEpisode(entry.path)
        if (episode != null) {
            if (sorter.isHomeEpisode(entry)) {
                home.add(homeVideo(entry))
            } else {
                episodes.getOrPut(normalize(episode.series)) { ArrayList() }
                    .add(episode.series to Episode(entry, episode.season, episode.episode, episode.title))
            }
        } else {
            val clean = cleanTitle(entry.name)
            if (sorter.kindOf(entry, clean.year) == VideoKind.HOME) home.add(homeVideo(entry))
            else films.add(Video(entry, clean.title, clean.year))
        }
    }
    val series = episodes.map { (key, list) ->
        val ordered = list.map { it.second }
            .sortedWith(compareBy<Episode> { it.season }.thenBy { it.number }.thenBy(NaturalOrder) { it.entry.name })
        Series(key, list.first().first, ordered)
    }
    return Videos(films, home, series)
}

/** [choices] zijn de mappen waarvan de gebruiker zelf koos wat erin staat. */
fun buildCatalog(
    index: MediaIndex?,
    tags: Map<String, TrackTags>,
    choices: Map<NasPath, VideoKind> = emptyMap(),
): Catalog {
    if (index == null) return Catalog()
    val tracks = ArrayList<Track>()
    // Nummers uit dezelfde map delen het pad van het album.
    val folders = HashMap<NasPath, NasPath>()
    val videos = ArrayList<NasEntry>()
    val photos = ArrayList<NasEntry>()
    val documents = ArrayList<NasEntry>()
    for (entry in index.items) {
        when (entry.kind) {
            FileKind.AUDIO -> {
                val tag = tags[entry.path.toUriString()]?.takeIf { it.modified == entry.modified && it.size == entry.size }
                tracks.add(trackOf(entry, tag) { folders.getOrPut(it) { it } })
            }
            FileKind.VIDEO -> videos.add(entry)
            FileKind.IMAGE -> photos.add(entry)
            else -> documents.add(entry)
        }
    }
    val albums = albumsOf(tracks)
    val sorted = videosOf(videos, VideoSorter(choices, index.folders, videos))
    val posters = findPosters(photos, sorted.films.map { it.entry }, sorted.home.map { it.entry }, sorted.series)
    val used = posters.values.mapTo(HashSet()) { it.path }
    return Catalog(
        tracks = tracks,
        albums = albums,
        artists = artistsOf(tracks, albums),
        films = sorted.films,
        series = sorted.series,
        homeVideos = sorted.home,
        photos = timeline(photos.filter { it.path !in used }),
        folders = index.folders,
        documents = documents,
        posters = posters,
    )
}
