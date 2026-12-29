package nl.nasi.app.data.media

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.random.Random

/** Met zelf opgebouwde JPEG-bytes: alleen de opbouw, geen echt beeld. */
class ExifPreviewTest {
    private val thumb = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 1, 2, 3, 4, 0xFF.toByte(), 0xD9.toByte())

    private class Bytes(private val little: Boolean) {
        val out = ByteArrayOutputStream()
        fun short(value: Int) = number(value, 2)
        fun long(value: Int) = number(value, 4)
        private fun number(value: Int, size: Int) = apply {
            for (i in 0 until size) out.write(value ushr 8 * if (little) i else size - 1 - i)
        }
        fun raw(bytes: ByteArray) = apply { out.write(bytes) }
        fun tag(tag: Int, type: Int, value: Int) = apply {
            short(tag).short(type).long(1)
            if (type == 3) short(value).short(0) else long(value)
        }
    }

    /** IFD0 met de stand en een verwijzing naar de EXIF-map, die de maten [width] x [height] heeft. */
    private fun tiff(
        little: Boolean,
        orientation: Int,
        width: Int,
        height: Int,
        picture: ByteArray?,
    ): ByteArray = Bytes(little).run {
        raw((if (little) "II" else "MM").toByteArray()).short(42).long(8)
        val exifAt = 8 + 2 + 2 * 12 + 4
        val thumbIfdAt = exifAt + 2 + 2 * 12 + 4
        short(2).tag(0x0112, 3, orientation).tag(0x8769, 4, exifAt).long(if (picture != null) thumbIfdAt else 0)
        short(2).tag(0xA002, 4, width).tag(0xA003, 4, height).long(0)
        if (picture != null) {
            short(2).tag(0x0201, 4, thumbIfdAt + 2 + 2 * 12 + 4).tag(0x0202, 4, picture.size).long(0)
            raw(picture)
        }
        out.toByteArray()
    }

    private fun segment(marker: Int, body: ByteArray): ByteArray =
        Bytes(false).run { raw(byteArrayOf(0xFF.toByte(), marker.toByte())).short(body.size + 2).raw(body).out.toByteArray() }

    private fun jpeg(
        little: Boolean = true,
        orientation: Int = 1,
        picture: ByteArray? = thumb,
        frame: Pair<Int, Int>? = 4000 to 3000,
    ): ByteArray {
        val exif = "Exif\u0000\u0000".toByteArray() + tiff(little, orientation, 40, 30, picture)
        val sof = frame?.let { (width, height) ->
            segment(0xC0, Bytes(false).run { raw(byteArrayOf(8)).short(height).short(width).out.toByteArray() })
        } ?: ByteArray(0)
        return byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + segment(0xE0, ByteArray(14)) +
            segment(0xE1, exif) + sof + segment(0xDA, ByteArray(10))
    }

    @Test fun findsThumbnailAndOrientationInBothByteOrders() {
        for (little in listOf(true, false)) {
            val found = exifPreview(jpeg(little, orientation = 6))!!
            assertArrayEquals(thumb, found.jpeg)
            assertEquals(6, found.orientation)
            assertEquals(4000 to 3000, found.width to found.height)
        }
    }

    @Test fun usesExifDimensionsWhenTheFrameIsNotReadYet() {
        val found = exifPreview(jpeg(frame = null))!!
        assertEquals(40 to 30, found.width to found.height)
    }

    @Test fun unknownOrientationIsUpright() {
        assertEquals(1, exifPreview(jpeg(orientation = 99))!!.orientation)
    }

    @Test fun withoutThumbnailOrExifNothing() {
        assertNull(exifPreview(jpeg(picture = null)))
        assertNull(exifPreview(jpeg(picture = byteArrayOf(1, 2, 3, 4, 5))))
        assertNull(exifPreview(byteArrayOf(0xFF.toByte(), 0xD8.toByte()) + segment(0xDA, ByteArray(20))))
        assertNull(exifPreview(ByteArray(0)))
        assertNull(exifPreview("geen plaatje maar tekst".toByteArray()))
    }

    @Test fun largeThumbnailComesOutWhole() {
        val large = thumb.copyOf(2) + ByteArray(60_000) { (it % 100).toByte() }
        assertArrayEquals(large, exifPreview(jpeg(picture = large))!!.jpeg)
    }

    /** Afgebroken: of de hele miniatuur, of niets. */
    @Test fun everyTruncationIsSafe() {
        val whole = jpeg()
        for (size in 0..whole.size) {
            val found = exifPreview(whole.copyOf(size))
            if (found != null) assertArrayEquals(thumb, found.jpeg)
        }
        assertNull(exifPreview(whole.copyOf(60)))
    }

    @Test fun damagedBytesNeverThrow() {
        val random = Random(1)
        val whole = jpeg()
        repeat(20_000) {
            val damaged = whole.copyOf()
            repeat(1 + random.nextInt(4)) {
                damaged[2 + random.nextInt(damaged.size - 2)] = listOf(0, -1, 127, -128, random.nextInt()).random(random).toByte()
            }
            exifPreview(damaged)
        }
    }

    @Test fun cropsTheBlackBarsOfAFourByThreeThumbnail() {
        assertEquals(Crop(0, 6, 160, 107), cropFor(160, 120, 6000, 4000))
        assertEquals(Crop(0, 15, 160, 90), cropFor(160, 120, 1920, 1080))
        assertEquals(Crop(35, 0, 90, 120), cropFor(160, 120, 3000, 4000))
        assertEquals(Crop(0, 0, 160, 120), cropFor(160, 120, 4000, 3000))
        assertEquals(Crop(0, 0, 160, 120), cropFor(160, 120, 0, 0))
    }

    @Test fun turnsForEveryOrientation() {
        assertEquals(Turn(0, false), turnFor(1))
        assertEquals(Turn(180, false), turnFor(3))
        assertEquals(Turn(90, false), turnFor(6))
        assertEquals(Turn(270, false), turnFor(8))
        assertEquals(listOf(true, true, true, true), listOf(2, 4, 5, 7).map { turnFor(it).mirrored })
    }
}
