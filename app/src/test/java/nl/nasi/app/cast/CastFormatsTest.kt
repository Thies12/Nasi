package nl.nasi.app.cast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CastFormatsTest {
    @Test
    fun aviAlleenNaarNasiTv() {
        assertNull(castMimeType("film.avi"))
        assertEquals("video/x-msvideo", castMimeType("Film.AVI", nasiTv = true))
    }

    @Test
    fun gewoneBestandenBlijvenGelijk() {
        for (tv in listOf(false, true)) {
            assertEquals("video/mp4", castMimeType("film.mp4", tv))
            assertEquals("audio/mpeg", castMimeType("lied.mp3", tv))
            assertNull(castMimeType("brief.pdf", tv))
        }
    }
}
