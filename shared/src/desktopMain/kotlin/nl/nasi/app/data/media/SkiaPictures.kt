package nl.nasi.app.data.media

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import coil3.ComponentRegistry
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.media.tags.readAudio
import org.jetbrains.skia.Image
import java.io.File

private const val SMALL_QUALITY = 70
private const val LARGE_QUALITY = 75

/** Wat Skia zelf kan lezen. */
private val READABLE = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

/** Wat Skia niet kan en [VideoPictures] wel. */
private val DECODED_BY_PLAYER = setOf("heic", "heif", "avif", "tif", "tiff")

/**
 * Beelden uit video's (en HEIC) komen van de speler van de app; die vult dit in. Zonder speler blijft het bij
 * een pictogram. Null uit [grab] betekent: hier komt nooit een plaatje uit; een fout: later nog eens.
 */
object VideoPictures {
    @Volatile var grab: ((NasClient, NasEntry, longest: Int) -> Image?)? = null
}

internal actual fun makeThumbs(
    client: NasClient,
    entry: NasEntry,
    large: Boolean,
    original: File?,
    temp: File,
    isCancelled: () -> Boolean,
): Thumbs? {
    val extension = entry.name.substringAfterLast('.').lowercase()
    val longest = if (large) LARGE_THUMB else SMALL_THUMB
    // Zonder manier om het te lezen geen merkteken "nooit een plaatje": later kan het misschien wel.
    val picture = when {
        entry.kind == FileKind.IMAGE && extension in READABLE ->
            decodeUpright(original?.readBytes() ?: downloaded(client, entry, temp, isCancelled), longest)
        entry.kind == FileKind.VIDEO || (entry.kind == FileKind.IMAGE && extension in DECODED_BY_PLAYER) ->
            (VideoPictures.grab ?: noPicture())(client, entry, longest)
        entry.kind == FileKind.AUDIO -> readAudio(client, entry).cover?.let { decodeUpright(it, longest) }
        else -> noPicture()
    } ?: return null
    return picture.use { full ->
        val (width, height) = scaledSize(full.width, full.height, SMALL_THUMB)
        val small = scaled(full, width, height).use { webp(it, SMALL_QUALITY) }
        Thumbs(small, if (large) webp(full, LARGE_QUALITY) else null)
    }
}

private fun downloaded(client: NasClient, entry: NasEntry, temp: File, isCancelled: () -> Boolean): ByteArray {
    temp.mkdirs()
    val file = File.createTempFile("thumb", null, temp)
    try {
        file.outputStream().use { client.download(entry.path, it, isCancelled = isCancelled) }
        return file.readBytes()
    } finally {
        file.delete()
    }
}

internal actual fun embeddedThumb(preview: ExifPreview): EmbeddedThumb? {
    val read = runCatching { Image.makeFromEncoded(preview.jpeg) }.getOrNull() ?: return null
    return read.use {
        val crop = cropFor(it.width, it.height, preview.width, preview.height)
        val turn = turnFor(preview.orientation)
        val bytes = turned(it, crop, turn).use { upright ->
            val (width, height) = scaledSize(upright.width, upright.height, SMALL_THUMB)
            scaled(upright, width, height).use { small -> webp(small, SMALL_QUALITY) }
        }
        EmbeddedThumb(bytes, it.width, it.height)
    }
}

internal actual fun tinyPicture(bytes: ByteArray, side: Int): ImageBitmap? {
    val read = runCatching { Image.makeFromEncoded(bytes) }.getOrNull() ?: return null
    return read.use {
        val (width, height) = scaledSize(it.width, it.height, side)
        scaled(it, width, height).use { small -> small.toComposeImageBitmap() }
    }
}

internal actual fun ComponentRegistry.Builder.platformDecoders() {
    add(UprightDecoder.Factory())
}

internal fun webp(image: Image, quality: Int): ByteArray =
    checkNotNull(image.encodeToData(org.jetbrains.skia.EncodedImageFormat.WEBP, quality)).bytes
