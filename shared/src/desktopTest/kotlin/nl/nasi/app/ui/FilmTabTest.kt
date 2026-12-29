package nl.nasi.app.ui

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.library.ResultType
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.library.buildCatalog
import nl.nasi.app.data.library.filmEntries
import nl.nasi.app.data.library.forShare
import nl.nasi.app.data.library.searchIndexOf
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.ui.film.FilmSort
import nl.nasi.app.ui.film.filmContent
import nl.nasi.app.ui.film.scrollLabel
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.kindChoices
import nl.nasi.app.ui.home.recentFor
import nl.nasi.app.ui.rack.rackItems
import org.junit.Assert.assertEquals
import org.junit.Test

class FilmTabTest {
    private fun file(path: String, modified: Long = 1_000) = NasEntry(NasPath("s", path), false, 10, modified)

    private val items = listOf(
        file("Films/Stille haven.mp4", 3_000),
        file("Films/Doos/Lange reis (2001).mp4"),
        file("Films/Doos/VID_20240312_101500.mp4"),
        file("Buren/Buren S01E01.mp4"),
        file("Zolder/Opa.mp4"),
    )
    private val catalog = buildCatalog(MediaIndex(items), emptyMap())

    /** Zonder series: hun tegels hebben een Android-adres nodig, dat hier niet bestaat. */
    private fun content(sort: FilmSort) = filmContent(catalog.forShare("s").copy(series = emptyList()), sort)

    @Test fun theRackHoldsNoHomeVideos() {
        val files = rackItems(catalog, "s", HomeKind.FILM).flatMap { item -> item.files.map { it.name } }.sorted()
        assertEquals(listOf("Buren S01E01.mp4", "Lange reis (2001).mp4", "Stille haven.mp4"), files)
    }

    @Test fun theTabHoldsFilmsAndSeriesOnly() {
        val found = content(FilmSort.NAME)
        assertEquals(listOf("Lange reis", "Stille haven"), found.films.map { it.title })
        assertEquals(listOf("Buren"), catalog.forShare("s").series.map { it.title })
        assertEquals(true, found.ownVideos)
    }

    @Test fun filmsCanBeSortedThreeWays() {
        assertEquals(listOf("Stille haven", "Lange reis"), content(FilmSort.ADDED).films.map { it.title })
        val byYear = content(FilmSort.YEAR).films
        assertEquals(listOf("2001", "Onbekend"), byYear.map { scrollLabel(it, FilmSort.YEAR) })
    }

    @Test fun recentlyOpenedHoldsOnlyFilms() {
        val films = filmEntries(catalog.forShare("s")).mapTo(HashSet()) { it.path }
        val recent = recentFor(Progress(recent = items), "s", FileKind.VIDEO, films)
        assertEquals(listOf("Stille haven.mp4", "Lange reis (2001).mp4", "Buren S01E01.mp4"), recent.map { it.name })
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
