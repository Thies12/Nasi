package nl.nasi.desktop

import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Test

/** Een liggende foto die de camera "een kwartslag draaien" noemt, moet staand in beeld komen. */
class UprightTest {
    @Test
    fun cameraTurnIsApplied() {
        val jpeg = Surface.makeRasterN32Premul(40, 20).use {
            it.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG, 90)!!.bytes
        }
        val turned = jpeg.copyOfRange(0, 2) + exif(6) + jpeg.copyOfRange(2, jpeg.size)
        val bytes = nl.nasi.app.data.media.uprightForTest(turned)
        assertEquals(20 to 40, bytes)
    }

    /** Het kleinste EXIF-blok met alleen de draairichting. */
    private fun exif(orientation: Int): ByteArray {
        val tiff = byteArrayOf(
            'M'.code.toByte(), 'M'.code.toByte(), 0, 42, 0, 0, 0, 8,
            0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, orientation.toByte(), 0, 0,
            0, 0, 0, 0,
        )
        val body = "Exif".toByteArray() + byteArrayOf(0, 0) + tiff
        return byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0, (body.size + 2).toByte()) + body
    }
}
