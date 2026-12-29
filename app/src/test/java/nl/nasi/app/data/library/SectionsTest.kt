package nl.nasi.app.data.library

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionsTest {
    private fun file(path: String, share: String = "s") = NasEntry(NasPath(share, path), false, 10, 1_000)

    private fun names(vararg paths: String) =
        fileGroups(paths.map { file(it) }).mapValues { (_, files) -> files.map { it.name } }

    @Test fun filesAreGroupedByType() {
        val found = names("a.epub", "b.cbr", "c.docx", "d.htm", "e.pdf", "f.key", "g.numbers", "h.zip")
        assertEquals(
            mapOf(
                FileGroup.BOOKS to listOf("a.epub", "b.cbr"),
                FileGroup.DOCUMENTS to listOf("c.docx", "d.htm"),
                FileGroup.PDF to listOf("e.pdf"),
                FileGroup.SLIDES to listOf("f.key"),
                FileGroup.SHEETS to listOf("g.numbers"),
                FileGroup.OTHER to listOf("h.zip"),
            ),
            found,
        )
        assertEquals(FileGroup.entries.toList(), found.keys.toList())
    }

    @Test fun pdfAndTextAmongBooksAreBooks() {
        val books = names("Lees/a.epub", "Lees/b.epub", "Lees/c.pdf", "Lees/d.txt", "Lees/e.epub")
        assertEquals(listOf(FileGroup.BOOKS), books.keys.toList())
        // Niet meer dan de helft is geen boekenmap.
        assertEquals(setOf(FileGroup.BOOKS, FileGroup.PDF), names("Werk/a.epub", "Werk/b.pdf").keys)
    }

    @Test fun companionsAreNotShownAndDoNotCount() {
        val found = names("Lees/a.epub", "Lees/a.nfo", "Lees/x.db", "Lees/b.pdf", "Lees/c.epub", "Film/f.SRT", "g.m3u")
        assertEquals(mapOf(FileGroup.BOOKS to listOf("a.epub", "b.pdf", "c.epub")), found)
    }

    @Test fun everyFileHasAtMostOneHomeWithinItsShare() {
        val items = listOf(
            "Films/Stille haven.mp4", "Films/Stille haven.srt", "Films/poster.jpg", "Films/VID_20240312_101500.mp4",
            "Buren/Buren S01E01.mp4", "Muziek/Plaat/01.mp3", "Muziek/Plaat/cover.jpg", "Foto/a.jpg", "Lees/a.epub",
        ).map { file(it) } + file("b.pdf", "t")
        val catalog = buildCatalog(MediaIndex(items), emptyMap()).forShare("s")
        val film = filmEntries(catalog).map { it.name }
        val photos = galleryTimeline(catalog, "s").map { it.entry.name }
        val files = fileGroups(catalog.documents).values.flatten().map { it.name }
        val music = catalog.tracks.map { it.entry.name }
        assertEquals(listOf("Stille haven.mp4", "Buren S01E01.mp4"), film)
        assertEquals(listOf("VID_20240312_101500.mp4", "a.jpg"), photos.sorted())
        assertEquals(listOf("a.epub"), files)
        assertEquals(listOf("01.mp3"), music)
        val all = film + photos + files + music
        assertEquals(all.size, all.toSet().size)
    }

    @Test fun oneShareKeepsOnlyItsOwnPartOfArtistsAndSeries() {
        val items = listOf(
            file("Muziek/Noord/Winter/01 IJs.mp3"),
            file("Muziek/Noord/Zomer/01 Zee.mp3", "t"),
            file("Buren/Buren S01E01.mp4"),
            file("Buren/Buren S01E02.mp4", "t"),
        )
        val catalog = buildCatalog(MediaIndex(items), emptyMap())
        val own = catalog.forShare("s")
        assertEquals(listOf("Winter"), own.artists.single().albums.map { it.title })
        assertEquals(1, own.artists.single().tracks.size)
        assertEquals(catalog.artists.single().key, own.artists.single().key)
        assertEquals(listOf(1), own.series.single().episodes.map { it.number })
        assertTrue(catalog.forShare("leeg").series.isEmpty())
    }
}
