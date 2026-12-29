package nl.nasi.app.data.library

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoKindTest {
    private fun file(path: String) = NasEntry(NasPath("s", path), false, 10, 1_000)

    private fun catalog(vararg paths: String, choices: Map<NasPath, VideoKind> = emptyMap()) =
        buildCatalog(MediaIndex(paths.map(::file)), emptyMap(), choices)

    private fun Catalog.filmNames() = films.map { it.entry.name }
    private fun Catalog.homeNames() = homeVideos.map { it.entry.name }

    private fun assertHome(vararg paths: String) {
        val found = catalog("Films/Anker.mp4", *paths)
        assertEquals(paths.map { it.substringAfterLast('/') }, found.homeNames())
    }

    private fun assertFilm(vararg paths: String) {
        val found = catalog(*paths)
        assertEquals(paths.map { it.substringAfterLast('/') }, found.filmNames())
    }

    @Test fun cameraNamesAreHomeEvenInAFilmFolder() = assertHome("Films/VID_20240312_101500.mp4", "Films/MVI_1234.mov")

    @Test fun personalFolderNamesAreHome() = assertHome(
        "Films/Camera/a.mp4", "Films/Oude telefoon/b.mp4", "Films/Mobiel/c.mp4", "Films/GoPro/d.mp4",
        "Films/DCIM/e.mp4", "Films/Filmpjes/f.mp4", "Films/Zomervakantie/g.mp4", "Films/Voetbalkamp/h.mp4",
        "Films/Verjaardag oma/i.mp4", "Films/Bruiloft/j.mp4", "Films/Thuisvideo's/k.mp4",
        "Films/Mijn eigen video's/l.mp4", "Films/Eigen/m.mp4", "Films/Vakantie/Dag 1/n.mp4",
    )

    @Test fun dateLikeFolderNamesAreHome() = assertHome(
        "Films/2006-04/a.mp4", "Films/2012-05-05/b.mp4", "Films/2004_0930 tuin/c.mp4", "Films/2011 01/d.mp4",
        "Films/20040930/e.mp4",
    )

    @Test fun bareNumbersAreNotDates() =
        assertFilm("Films/24/a.mp4", "Films/1917/b.mp4", "Films/2012/c.mp4", "Films/Stad 2049 10bit/d.mp4")

    @Test fun aYearInParenthesesAlwaysMeansFilm() = assertFilm(
        "Films/Vakantie/Het Kamp (2013).mp4",
        "Los/Bruiloft (1999)/bruiloft.mp4",
        "Films/2011 01/Winter (2011).mp4",
        "Los/Titel (2013).mp4",
    )

    @Test fun outsideTheFilmFolderIsHomeEvenWithAYear() =
        assertHome("Los/Opa.mp4", "Los/Feest 2011.mp4", "Series/Buren/Extra.mp4")

    @Test fun withoutAnyFilmFolderAYearStillMeansFilm() {
        val found = catalog("Los/Feest.2011.mp4", "Los/Opa.mp4")
        assertEquals(listOf("Feest.2011.mp4"), found.filmNames())
        assertEquals(listOf("Opa.mp4"), found.homeNames())
    }

    @Test fun anEmptyFilmFolderCountsToo() {
        val folder = NasEntry(NasPath("s", "Films"), true, 0, 1)
        val index = MediaIndex(listOf(file("Los/Feest.2011.mp4")), folders = listOf(folder))
        assertEquals(1, buildCatalog(index, emptyMap()).homeVideos.size)
    }

    @Test fun episodesStaySeriesUnlessTheFolderLooksPersonal() {
        val found = catalog("Films/Anker.mp4", "Buren/Seizoen 1/01 Start.mp4", "Vakantie/Seizoen 1/01 Zee.mp4")
        assertEquals(listOf("Buren"), found.series.map { it.title })
        assertEquals(listOf("01 Zee.mp4"), found.homeNames())
    }

    @Test fun aChoiceForTheNearestFolderWinsAndCanBeUndone() {
        val paths = arrayOf("Films/Anker.mp4", "Films/Doos/a.mp4", "Films/Doos/Diep/b.mp4", "Films/Doos/VID_1234.mp4")
        val outer = NasPath("s", "Films/Doos")
        val inner = NasPath("s", "Films/Doos/Diep")
        val none = emptyMap<NasPath, VideoKind>()

        val home = none.choosing(outer, VideoKind.HOME)
        assertEquals(listOf("Anker.mp4"), catalog(*paths, choices = home).filmNames())

        val nested = home.choosing(inner, VideoKind.FILM)
        assertEquals(listOf("Anker.mp4", "b.mp4"), catalog(*paths, choices = nested).filmNames())

        val films = none.choosing(outer, VideoKind.FILM)
        assertTrue(catalog(*paths, choices = films).homeVideos.isEmpty())

        assertEquals(home, nested.choosing(inner, null))
        assertEquals(catalog(*paths), catalog(*paths, choices = home.choosing(outer, null)))
    }

    @Test fun aChoiceAlsoMovesEpisodes() {
        val path = "Buren/Buren S01E01.mp4"
        val folder = NasPath("s", "Buren")
        val home = catalog(path, choices = mapOf(folder to VideoKind.HOME))
        assertTrue(home.series.isEmpty())
        assertEquals(1, home.homeVideos.size)
        val personal = "Vakantie/Buren S01E01.mp4"
        assertFalse(catalog(personal, choices = mapOf(NasPath("s", "Vakantie") to VideoKind.FILM)).series.isEmpty())
    }
}
