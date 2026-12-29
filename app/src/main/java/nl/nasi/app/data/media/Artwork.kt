package nl.nasi.app.data.media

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

/** De miniaturen van een plaatje, klaar om te bewaren. [large] alleen als erom gevraagd is. */
internal class Thumbs(val small: ByteArray, val large: ByteArray?)

/**
 * Maakt de miniaturen van [entry]: uit een foto, een videobeeld of de hoes. Null als er zeker geen plaatje is.
 * [original] is de foto als die al op de telefoon staat; anders wordt hij tijdelijk in [temp] gezet.
 * Het bestand op de NAS wordt alleen gelezen.
 */
internal fun makeThumbs(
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
