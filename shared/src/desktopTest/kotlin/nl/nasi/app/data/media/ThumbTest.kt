package nl.nasi.app.data.media

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbTest {
    private fun entry(name: String) = NasEntry(NasPath("s", name), false, 5, 6)

    @Test fun scalesTheLongestSideAndNeverUp() {
        assertEquals(320 to 240, scaledSize(8000, 6000, SMALL_THUMB))
        assertEquals(540 to 720, scaledSize(6000, 8000, LARGE_THUMB))
        assertEquals(300 to 200, scaledSize(300, 200, SMALL_THUMB))
        assertEquals(320 to 1, scaledSize(10_000, 2, SMALL_THUMB))
    }

    @Test fun picksTheSizeByPixels() {
        assertFalse(needsLarge(168, 168))
        assertTrue(needsLarge(360, 360))
        assertTrue(needsLarge(200, 600))
    }

    @Test fun onlyCoversGetBothSizesAtOnce() {
        assertTrue(isCover(entry("lied.mp3")))
        assertTrue(isCover(entry("Poster.jpg")))
        assertTrue(isCover(entry("film-poster.png")))
        assertFalse(isCover(entry("IMG_1.jpg")))
    }

    @Test fun keyChangesWithTheFileAndTheUser() {
        val file = entry("a.jpg")
        assertNotEquals(cacheKey("jan", file), cacheKey("piet", file))
        assertNotEquals(cacheKey("jan", file), cacheKey("jan", file.copy(modified = 7)))
        assertNotEquals(cacheKey("jan", file), cacheKey("jan", file.copy(size = 8)))
    }

    @Test fun onlyNoPictureWhenReadingWentWell() {
        assertNull(artworkOf<String>({ null }) { null })
        assertEquals("hoes", artworkOf({ null }) { "hoes" })
    }

    /** Netwerk of toegang: dan weten we niets en komt er geen merkteken. */
    @Test fun readErrorsComeThrough() {
        val lost = NasException(NasException.Reason.INTERRUPTED)
        assertThrows(NasException::class.java) { artworkOf<String>({ lost }) { null } }
        assertThrows(NasException::class.java) { artworkOf<String>({ lost }) { throw RuntimeException() } }
        assertThrows(IllegalStateException::class.java) { artworkOf<String>({ null }) { throw IllegalStateException() } }
    }
}
