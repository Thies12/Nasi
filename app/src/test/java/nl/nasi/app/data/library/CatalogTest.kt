package nl.nasi.app.data.library

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogTest {
    private fun file(path: String) = NasEntry(NasPath("s", path), false, 10, 1_000)
    private fun catalog(vararg paths: String, tags: Map<String, TrackTags> = emptyMap()) =
        buildCatalog(MediaIndex(paths.map(::file)), tags)

    private fun tag(path: String, tags: TrackTags) =
        NasPath("s", path).toUriString() to tags.copy(modified = 1_000, size = 10)

    @Test fun derivesMusicFromFolders() {
        val catalog = catalog(
            "Muziek/Noord/Winter/02 Sneeuw.mp3",
            "Muziek/Noord/Winter/01 - IJs.mp3",
            "Muziek/Noord/Zomer/CD2/01 Zee.mp3",
            "Muziek/Noord/Zomer/CD1/01 Zand.mp3",
            "Muziek/los.mp3",
        )
        assertEquals(listOf("Noord"), catalog.artists.map { it.name })
        assertEquals(listOf("Winter", "Zomer"), catalog.albums.map { it.title }.sorted())
        assertEquals(listOf("IJs", "Sneeuw"), catalog.albums.first { it.title == "Winter" }.tracks.map { it.title })
        assertEquals(listOf("Zand", "Zee"), catalog.albums.first { it.title == "Zomer" }.tracks.map { it.title })
        assertEquals(5, catalog.tracks.size)
    }

    @Test fun compilationWithAlbumArtistStaysOneAlbum() {
        val paths = arrayOf("Muziek/Mix/a.mp3", "Muziek/Mix/b.mp3")
        val tags = mapOf(
            tag(paths[0], TrackTags(title = "Eerste", artist = "Anna", albumArtist = "Diverse artiesten", album = "Hits", track = 2)),
            tag(paths[1], TrackTags(title = "Tweede", artist = "Bram", albumArtist = "Diverse artiesten", album = "Hits", track = 1)),
        )
        val catalog = catalog(*paths, tags = tags)
        assertEquals(1, catalog.albums.size)
        assertEquals("Diverse artiesten", catalog.albums[0].artist)
        assertEquals(listOf("Tweede", "Eerste"), catalog.albums[0].tracks.map { it.title })
        assertEquals(setOf("Anna", "Bram"), catalog.artists.map { it.name }.toSet())
    }

    @Test fun albumStaysWholeWhileTagsAreStillBeingRead() {
        val paths = arrayOf("Muziek/Noord/Winter/01 IJs.mp3", "Muziek/Noord/Winter/02 Sneeuw.mp3")
        val tags = mapOf(tag(paths[0], TrackTags(artist = "Noord", albumArtist = "Noord", album = "Winter")))
        assertEquals(1, catalog(*paths, tags = tags).albums.size)
        assertEquals(catalog(*paths).albums[0].key, catalog(*paths, tags = tags).albums[0].key)
    }

    @Test fun ignoresTagsOfAnOlderVersionOfTheFile() {
        val path = "Muziek/Noord/Winter/01 IJs.mp3"
        val tags = mapOf(NasPath("s", path).toUriString() to TrackTags(modified = 1, size = 10, title = "Oud"))
        assertEquals("IJs", catalog(path, tags = tags).tracks[0].title)
    }

    @Test fun sortsVideosIntoFilmsSeriesAndOwnRecordings() {
        val catalog = catalog(
            "Films/Stille.haven.mp4",
            "Downloads/De.Tocht.2011.720p.mp4",
            "Series/Buren/Seizoen 1/02 Feest.mp4",
            "Series/Buren/Seizoen 1/01 Start.mp4",
            "Video's/VID_20240312_101500.mp4",
            "Video's/Opa vertelt.mp4",
            "Documenten/brief.pdf",
        )
        assertEquals(listOf("Stille haven", "De Tocht"), catalog.films.map { it.title })
        assertEquals(listOf(1, 2), catalog.series.single().episodes.map { it.number })
        assertEquals(1, catalog.homeVideos.size)
        assertEquals(listOf("Opa vertelt"), catalog.otherVideos.map { it.title })
        assertEquals(1, catalog.documents.size)
    }

    @Test fun findsTheNextEpisode() {
        val series = catalog("Series/Buren/Buren S01E01.mp4", "Series/Buren/Buren S01E02.mp4").series.single()
        val (first, second) = series.episodes.map { it.entry.path.toUriString() }
        assertEquals(null, nextEpisode(series, emptyList(), emptyList()))
        assertEquals(1, nextEpisode(series, listOf(first), emptyList())!!.number)
        assertEquals(2, nextEpisode(series, emptyList(), listOf(first))!!.number)
        assertEquals(null, nextEpisode(series, emptyList(), listOf(first, second)))
    }
}
