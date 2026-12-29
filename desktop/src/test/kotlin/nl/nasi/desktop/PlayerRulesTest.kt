package nl.nasi.desktop

import nl.nasi.desktop.music.playOrder
import nl.nasi.desktop.video.languageName
import nl.nasi.desktop.video.renderSize
import nl.nasi.desktop.video.subtitlesFor
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerRulesTest {
    @Test
    fun shuffleStartsAtTheChosenSong() {
        assertEquals(listOf(0, 1, 2, 3), playOrder(4, 2, false))
        assertEquals(listOf(2, 3, 1, 0), playOrder(4, 2, true) { it.reversed() })
        assertEquals((0 until 50).toList(), playOrder(50, 7, true).sorted())
        assertEquals(emptyList<Int>(), playOrder(0, 0, true))
    }

    @Test
    fun subtitlesBelongToTheirOwnVideo() {
        val names = listOf(
            "Film.srt", "Film.nl.srt", "Film - en.ass", "Film 2.srt", "Filmpje.srt", "Film.jpg", "film.de.vtt",
        )
        assertEquals(
            listOf("Film.srt", "Film.nl.srt", "Film - en.ass", "film.de.vtt"),
            subtitlesFor("Film.mp4", names).map { it.first },
        )
        assertEquals(listOf("Ondertiteling", "Nederlands", "Engels", "Duits"), subtitlesFor("Film.mp4", names).map { it.second })
    }

    @Test
    fun languagesAreWrittenInDutch() {
        assertEquals(listOf("Nederlands", "Nederlands", "Engels", "xyz"), listOf("nld", "dut", "en", "xyz").map(::languageName))
    }

    @Test
    fun framesAreDrawnAtASensibleSize() {
        assertEquals(1280 to 720, renderSize(640, 360, 1920, 1080))
        assertEquals(1920 to 1080, renderSize(3840, 2160, 2560, 1440))
        assertEquals(800 to 450, renderSize(1920, 1080, 800, 600))
        assertEquals(0 to 0, renderSize(0, 0, 800, 600))
    }
}
