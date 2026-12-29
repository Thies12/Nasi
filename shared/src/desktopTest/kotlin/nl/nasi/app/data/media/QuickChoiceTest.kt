package nl.nasi.app.data.media

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickChoiceTest {
    private fun entry(name: String) = NasEntry(NasPath("s", name), false, 5, 6)
    private val photo = entry("foto.JPG")

    private fun source(vararg stored: String, of: NasEntry = photo) = quickSource(of) { it in stored }

    @Test fun storedGoesBeforeReading() {
        assertEquals(QuickSource.SMALL, source("$SMALL_THUMB", QUICK))
        assertEquals(QuickSource.QUICK_STORED, source(QUICK))
        assertEquals(QuickSource.READ, source())
        assertEquals(QuickSource.READ, source("$LARGE_THUMB"))
    }

    @Test fun rememberedAbsenceIsNotReadAgain() {
        assertEquals(QuickSource.NONE, source(NO_QUICK))
        assertEquals(QuickSource.NONE, source(NO_PICTURE, "$SMALL_THUMB"))
        assertEquals(QuickSource.NONE, source(of = entry("foto.heic")))
        assertEquals(QuickSource.SMALL, source("$SMALL_THUMB", of = entry("foto.png")))
    }

    @Test fun onlySmallPhotoTilesTryTheStartFirst() {
        assertTrue(readsStartFirst(photo, large = false, hasOriginal = false))
        assertFalse(readsStartFirst(photo, large = true, hasOriginal = false))
        assertFalse(readsStartFirst(photo, large = false, hasOriginal = true))
        assertFalse(readsStartFirst(entry("poster.jpg"), large = false, hasOriginal = false))
        assertFalse(readsStartFirst(entry("a.png"), large = false, hasOriginal = false))
    }

    @Test fun aLargeEmbeddedThumbnailIsTheSmallOne() {
        assertTrue(replacesSmall(photo, 512, 341, 6000, 4000))
        assertTrue(replacesSmall(photo, 240, 320, 3000, 4000))
        assertFalse(replacesSmall(photo, 160, 120, 4000, 3000))
        assertFalse(replacesSmall(entry("poster.jpg"), 512, 384, 4000, 3000))
    }

    @Test fun aThumbnailThatWouldNeedCroppingOrHasUnknownShapeIsOnlyTheQuickOne() {
        assertTrue(replacesSmall(photo, 320, 240, 4032, 3000))
        assertFalse(replacesSmall(photo, 320, 240, 6000, 4000))
        assertFalse(replacesSmall(photo, 320, 240, 3000, 4000))
        assertFalse(replacesSmall(photo, 320, 240, 0, 0))
        assertFalse(replacesSmall(photo, 320, 240, 4000, 0))
    }

    @Test fun noMarkerForAnUnrecognisableFile() {
        assertTrue(canMark(photo))
        assertFalse(canMark(photo.copy(size = 0, modified = 0)))
    }
}
