package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry

/**
 * Alleen wat in de gedeelde map [share] staat. Artiesten, albums en series die in allebei staan houden hun
 * naam en sleutel, met alleen de nummers en afleveringen van deze share.
 */
fun Catalog.forShare(share: String): Catalog {
    fun List<NasEntry>.here() = filter { it.path.share == share }
    fun Album.here(): Album? = tracks.filter { it.entry.path.share == share }
        .takeIf { it.isNotEmpty() }?.let { copy(tracks = it) }
    return Catalog(
        tracks = tracks.filter { it.entry.path.share == share },
        albums = albums.mapNotNull { it.here() },
        artists = artists.mapNotNull { artist ->
            val songs = artist.tracks.filter { it.entry.path.share == share }
            if (songs.isEmpty()) null else artist.copy(albums = artist.albums.mapNotNull { it.here() }, tracks = songs)
        },
        films = films.filter { it.entry.path.share == share },
        series = series.mapNotNull { one ->
            val episodes = one.episodes.filter { it.entry.path.share == share }
            if (episodes.isEmpty()) null else one.copy(episodes = episodes)
        },
        homeVideos = homeVideos.filter { it.entry.path.share == share },
        photos = photos.inShare(share),
        folders = folders.here(),
        documents = documents.here(),
        posters = posters.filterKeys { it.share == share },
    )
}
