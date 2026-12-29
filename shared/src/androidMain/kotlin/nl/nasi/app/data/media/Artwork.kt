package nl.nasi.app.data.media

import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import coil3.ComponentRegistry
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.os.Build
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer

private const val SMALL_QUALITY = 70
private const val LARGE_QUALITY = 75

internal actual fun makeThumbs(
    client: NasClient,
    entry: NasEntry,
    large: Boolean,
    original: File?,
    temp: File,
    isCancelled: () -> Boolean,
): Thumbs? {
    val longest = if (large) LARGE_THUMB else SMALL_THUMB
    val bitmap = when (entry.kind) {
        FileKind.IMAGE -> if (original != null) decode(ImageDecoder.createSource(original), longest)
        else downloaded(client, entry, longest, temp, isCancelled)
        FileKind.VIDEO -> withRetriever(client, entry) { retriever, readError ->
            frameOf(retriever, longest, readError)
        }
        FileKind.AUDIO -> withRetriever(client, entry) { retriever, _ ->
            retriever.embeddedPicture?.let { decode(ImageDecoder.createSource(ByteBuffer.wrap(it)), longest) }
        }
        else -> null
    } ?: return null
    return thumbsOf(bitmap, large)
}

private fun downloaded(
    client: NasClient,
    entry: NasEntry,
    longest: Int,
    temp: File,
    isCancelled: () -> Boolean,
): Bitmap? {
    temp.mkdirs()
    val file = File.createTempFile("thumb", null, temp)
    try {
        file.outputStream().use { client.download(entry.path, it, isCancelled = isCancelled) }
        return decode(ImageDecoder.createSource(file), longest)
    } finally {
        file.delete()
    }
}

/** Leest meteen verkleind, zodat een grote foto weinig geheugen kost; draait volgens de EXIF-gegevens. */
private fun decode(source: ImageDecoder.Source, longest: Int): Bitmap? = try {
    ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        val (width, height) = scaledSize(info.size.width, info.size.height, longest)
        decoder.setTargetSize(width, height)
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
} catch (error: ImageDecoder.DecodeException) {
    // Kapot of onbekend beeld: daar komt nooit een plaatje uit. Een leesfout is iets anders.
    if (error.error == ImageDecoder.DecodeException.SOURCE_EXCEPTION) throw error
    null
}

private fun <T> withRetriever(
    client: NasClient,
    entry: NasEntry,
    extract: (MediaMetadataRetriever, readError: () -> Throwable?) -> T?,
): T? =
    NasMediaDataSource(client.openRead(entry.path)).use { source ->
        val retriever = MediaMetadataRetriever()
        try {
            artworkOf({ source.failure }) {
                retriever.setDataSource(source)
                extract(retriever) { source.failure }
            }
        } finally {
            retriever.release()
        }
    }

internal fun thumbsOf(bitmap: Bitmap, large: Boolean): Thumbs {
    val (width, height) = scaledSize(bitmap.width, bitmap.height, SMALL_THUMB)
    val small = Bitmap.createScaledBitmap(bitmap, width, height, true)
    val result = Thumbs(
        compressed(small, SMALL_QUALITY),
        if (large) compressed(bitmap, LARGE_QUALITY) else null,
    )
    if (small !== bitmap) small.recycle()
    bitmap.recycle()
    return result
}

/** WebP houdt doorzichtigheid en is kleiner dan JPEG. */
private fun compressed(bitmap: Bitmap, quality: Int): ByteArray {
    @Suppress("DEPRECATION")
    val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
    return ByteArrayOutputStream().also { bitmap.compress(format, quality, it) }.toByteArray()
}

internal actual fun embeddedThumb(preview: ExifPreview): EmbeddedThumb? {
    val read = BitmapFactory.decodeByteArray(preview.jpeg, 0, preview.jpeg.size) ?: return null
    val crop = cropFor(read.width, read.height, preview.width, preview.height)
    val turn = turnFor(preview.orientation)
    val matrix = Matrix().apply {
        postRotate(turn.degrees.toFloat())
        if (turn.mirrored) postScale(-1f, 1f)
    }
    val width = read.width
    val height = read.height
    val result = Bitmap.createBitmap(read, crop.x, crop.y, crop.width, crop.height, matrix, true)
    if (result !== read) read.recycle()
    return EmbeddedThumb(thumbsOf(result, false).small, width, height)
}

internal actual fun tinyPicture(bytes: ByteArray, side: Int): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    var sample = 1
    while (maxOf(options.outWidth, options.outHeight) / (sample * 2) >= side) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    options.inPreferredConfig = Bitmap.Config.RGB_565
    val read = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    val (width, height) = scaledSize(read.width, read.height, side)
    val small = Bitmap.createScaledBitmap(read, width, height, true)
    // Met doorzichtigheid komt er toch een groter formaat uit.
    val lean = if (small.config == Bitmap.Config.RGB_565) small else small.copy(Bitmap.Config.RGB_565, false)
    return lean.asImageBitmap()
}

internal actual fun ComponentRegistry.Builder.platformDecoders() = Unit

/** Voor de fotoback-up: de miniatuur meteen van het bestand op de telefoon; [picture] wordt weggegooid. */
fun NasImages.storeSmall(entry: NasEntry, picture: Bitmap) = putSmall(entry, thumbsOf(picture, false).small)
