package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.GregorianCalendar

class LibraryNamesTest {
    @Test fun normalizesCaseAccentsAndPunctuation() {
        assertEquals("cafe de nuit", normalize("Café-de_Nuit"))
        assertEquals("zoe band", normalize("  Zoë & Band "))
        assertEquals("fotos 2024", normalize("Foto's (2024)"))
    }

    @Test fun cleansTitles() {
        assertEquals(CleanTitle("The Movie", 2019), cleanTitle("The.Movie.2019.1080p.x264.mkv"))
        assertEquals(CleanTitle("De lange tocht", 2004), cleanTitle("De lange tocht (2004) [NL subs].mp4"))
        assertEquals(CleanTitle("Stille haven"), cleanTitle("Stille_haven.BluRay.DTS-groep.avi"))
        assertEquals(CleanTitle("1917", 2019), cleanTitle("1917.2019.720p.mp4"))
        assertEquals(CleanTitle("Verjaardag #2"), cleanTitle("Verjaardag #2.mp4"))
        assertEquals(CleanTitle("Deel 2. Het vervolg"), cleanTitle("Deel 2. Het vervolg.mp4"))
    }

    private fun episode(path: String) = parseEpisode(NasPath("s", path))

    @Test fun recognisesEpisodes() {
        assertEquals(EpisodeInfo("De Vuurtoren", 1, 2, "Mist"), episode("Series/De Vuurtoren/De.Vuurtoren.S01E02.Mist.720p.mp4"))
        assertEquals(EpisodeInfo("Buren", 1, 4, null), episode("Series/Buren/Buren.S01E04.720p.WEB-DL.mp4"))
        assertEquals(EpisodeInfo("Buren", 2, 5, null), episode("Series/Buren/Buren 2x05.mp4"))
        assertEquals(EpisodeInfo("Noorderlicht", 2, 5, "Terug"), episode("Series/Noorderlicht/Seizoen 2/05 - Terug.mp4"))
        assertEquals(EpisodeInfo("Noorderlicht", 1, 3, null), episode("Series/Noorderlicht/S01/Aflevering 3.mp4"))
        assertEquals(EpisodeInfo("Kade 9", 3, 1, null), episode("Series/Kade 9/Season 3/s03e01.mkv"))
        assertNull(episode("Films/Vakantie 2024.mp4"))
        assertNull(episode("Video's/VID_20240312_101500.mp4"))
    }

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int) =
        GregorianCalendar(year, month - 1, day, hour, minute, second).timeInMillis

    @Test fun readsDatesFromCameraNames() {
        assertEquals(millis(2024, 3, 12, 10, 15, 30), dateFromName("IMG_20240312_101530.jpg"))
        assertEquals(millis(2026, 7, 14, 9, 0, 1), dateFromName("2026-07-14 090001.jpg"))
        assertEquals(millis(2023, 12, 31, 12, 0, 0), dateFromName("IMG-20231231-WA0004.jpg"))
        assertNull(dateFromName("foto 12.jpg"))
        assertNull(dateFromName("scan 20240231.jpg"))
        val plain = NasEntry(NasPath("s", "foto.jpg"), false, 1, 77)
        assertEquals(77L, takenAt(plain))
        assertTrue(isCameraName("VID_20260714_120000.mp4"))
        assertTrue(!isCameraName("Vakantiefilm.mp4"))
        val march = Calendar.getInstance().apply { timeInMillis = takenAt(plain.copy(path = NasPath("s", "20240301_1.jpg"))) }
        assertEquals(Calendar.MARCH, march.get(Calendar.MONTH))
    }
}
