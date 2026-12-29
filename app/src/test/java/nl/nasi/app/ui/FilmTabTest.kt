package nl.nasi.app.ui

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.library.ResultType
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.library.buildCatalog
import nl.nasi.app.data.library.searchIndexOf
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.filmGroups
import nl.nasi.app.ui.home.homeShelves
import nl.nasi.app.ui.home.kindChoices
import nl.nasi.app.ui.home.recentFor
import nl.nasi.app.ui.rack.rackItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FilmTabTest {
    private fun file(path: String) = NasEntry(NasPath("s", path), false, 10, 1_000)

    private val items = listOf(
        file("Films/Stille haven.mp4"),
        file("Films/Doos/Lange reis (2001).mp4"),
        file("Films/Doos/VID_20240312_101500.mp4"),
        file("Buren/Buren S01E01.mp4"),
        file("Zolder/Opa.mp4"),
    )
    private val catalog = buildCatalog(MediaIndex(items), emptyMap())

    private fun shelfFiles(home: Boolean) = homeShelves(catalog, "s", HomeKind.FILM, home)
        .flatMap { shelf -> shelf.items.flatMap { item -> item.files.map { it.name } } }.sorted()

    @Test fun theRackHoldsNoHomeVideos() {
        val files = rackItems(catalog, "s", HomeKind.FILM).flatMap { item -> item.files.map { it.name } }.sorted()
        assertEquals(listOf("Buren S01E01.mp4", "Lange reis (2001).mp4", "Stille haven.mp4"), files)
    }

    @Test fun aMixedFolderIsSplitByFile() {
        assertEquals(listOf("Buren S01E01.mp4", "Lange reis (2001).mp4", "Stille haven.mp4"), shelfFiles(false))
        assertEquals(listOf("Opa.mp4", "VID_20240312_101500.mp4"), shelfFiles(true))
    }

    @Test fun recentlyOpenedIsSplitToo() {
        val progress = Progress(recent = items)
        val groups = filmGroups(catalog, "s")
        assertEquals(
            listOf("VID_20240312_101500.mp4", "Opa.mp4"),
            recentFor(progress, "s", HomeKind.FILM, groups.paths(true)).map { it.name },
        )
        assertEquals(3, recentFor(progress, "s", HomeKind.FILM, groups.paths(false)).size)
    }

    @Test fun theChoiceOnlyShowsWhenThereIsSomethingToChoose() {
        val both = filmGroups(catalog, "s")
        assertTrue(both.both)
        assertFalse(both.showHome(false))
        assertTrue(both.showHome(true))

        val onlyFilms = filmGroups(buildCatalog(MediaIndex(listOf(file("Films/a.mp4"))), emptyMap()), "s")
        assertFalse(onlyFilms.both)
        assertFalse(onlyFilms.showHome(true))

        val onlyHome = filmGroups(buildCatalog(MediaIndex(listOf(file("Los/a.mp4"))), emptyMap()), "s")
        assertFalse(onlyHome.both)
        assertTrue(onlyHome.showHome(false))
    }

    @Test fun aFilmFolderWithHomeVideosGetsAnotherHeading() {
        fun titles(of: List<String>) =
            homeShelves(buildCatalog(MediaIndex(of.map(::file)), emptyMap()), "s", HomeKind.FILM, true)
                .flatMap { shelf -> listOf(shelf.title) + shelf.items.map { it.title } }
        // Als kaart onder "Meer mappen" en als kop van een eigen rij.
        assertEquals(listOf("Meer mappen", "Uit de map Films"), titles(listOf("Films/VID_20240312_101500.mp4")))
        val row = titles(listOf("Films/A/VID_20240312_101500.mp4", "Films/B/VID_20240313_101500.mp4"))
        assertEquals("Uit de map Films", row.first())
    }

    @Test fun theMenuOffersOnlyWhatChangesSomething() {
        fun choices(folder: String, chosen: Boolean = false) = kindChoices(catalog, NasPath("s", folder), chosen)
        assertEquals(listOf(VideoKind.HOME), choices("Buren"))
        assertEquals(listOf(VideoKind.FILM), choices("Zolder"))
        assertEquals(listOf(VideoKind.HOME, VideoKind.FILM), choices("Films"))
        assertEquals(listOf(VideoKind.FILM, null), choices("Zolder", chosen = true))
    }

    @Test fun searchTellsHomeVideosApart() {
        val search = searchIndexOf(catalog)
        assertEquals(ResultType.HOME_VIDEO, search.search("opa").single().type)
        assertEquals(ResultType.VIDEO, search.search("stille").single().type)
    }
}
