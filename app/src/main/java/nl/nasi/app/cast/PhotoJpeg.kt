package nl.nasi.app.cast

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

private const val MAX_WIDTH = 1920
private const val MAX_HEIGHT = 1080

/** Een JPEG van hooguit 1920x1080. ImageDecoder draait het beeld al volgens de EXIF-gegevens. */
fun scaledJpeg(original: ByteArray): ByteArray {
    val source = ImageDecoder.createSource(ByteBuffer.wrap(original))
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val (width, height) = info.size.width to info.size.height
        val scale = minOf(1f, MAX_WIDTH / width.toFloat(), MAX_HEIGHT / height.toFloat())
        decoder.setTargetSize((width * scale).toInt().coerceAtLeast(1), (height * scale).toInt().coerceAtLeast(1))
    }
    return ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        .also { bitmap.recycle() }
}
