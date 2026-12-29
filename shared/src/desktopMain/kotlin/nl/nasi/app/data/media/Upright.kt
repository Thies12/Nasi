package nl.nasi.app.data.media

import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.size.pxOrElse
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedOrigin
import org.jetbrains.skia.Image
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Surface

private val SMOOTH: SamplingMode = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)

/** Het plaatje rechtop volgens de EXIF-gegevens en hooguit [longest] groot. Null als het niet te lezen is. */
internal fun decodeUpright(bytes: ByteArray, longest: Int): Image? = runCatching {
    Codec.makeFromData(Data.makeFromBytes(bytes)).use { codec ->
        val bitmap = Bitmap()
        bitmap.allocPixels(codec.imageInfo)
        codec.readPixels(bitmap)
        val full = Image.makeFromBitmap(bitmap.setImmutable())
        val turn = turnOf(codec.encodedOrigin)
        val (width, height) = scaledSize(full.width, full.height, longest)
        val small = if (width == full.width) full else scaled(full, width, height).also { full.close() }
        turned(small, Crop(0, 0, small.width, small.height), turn).also { small.close() }
    }
}.getOrNull()

private fun turnOf(origin: EncodedOrigin): Turn = turnFor(
    when (origin) {
        EncodedOrigin.TOP_RIGHT -> 2
        EncodedOrigin.BOTTOM_RIGHT -> 3
        EncodedOrigin.BOTTOM_LEFT -> 4
        EncodedOrigin.LEFT_TOP -> 5
        EncodedOrigin.RIGHT_TOP -> 6
        EncodedOrigin.RIGHT_BOTTOM -> 7
        EncodedOrigin.LEFT_BOTTOM -> 8
        else -> 1
    },
)

internal fun scaled(image: Image, width: Int, height: Int): Image {
    val surface = Surface.makeRasterN32Premul(width, height)
    return surface.use {
        it.canvas.drawImageRect(
            image,
            Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
            Rect.makeWH(width.toFloat(), height.toFloat()),
            SMOOTH,
            null,
            true,
        )
        it.makeImageSnapshot()
    }
}

/** Snijdt [crop] uit, draait dat en spiegelt het daarna als dat moet. */
internal fun turned(image: Image, crop: Crop, turn: Turn): Image {
    val sideways = turn.degrees % 180 != 0
    val width = if (sideways) crop.height else crop.width
    val height = if (sideways) crop.width else crop.height
    return Surface.makeRasterN32Premul(width, height).use { surface ->
        val canvas = surface.canvas
        canvas.translate(width / 2f, height / 2f)
        if (turn.mirrored) canvas.scale(-1f, 1f)
        canvas.rotate(turn.degrees.toFloat())
        canvas.drawImageRect(
            image,
            Rect.makeXYWH(crop.x.toFloat(), crop.y.toFloat(), crop.width.toFloat(), crop.height.toFloat()),
            Rect.makeXYWH(-crop.width / 2f, -crop.height / 2f, crop.width.toFloat(), crop.height.toFloat()),
            SMOOTH,
            null,
            true,
        )
        surface.makeImageSnapshot()
    }
}

/** Grote foto's op Windows: Coil let daar zelf niet op de draairichting uit de camera. */
internal class UprightDecoder(private val result: SourceFetchResult, private val options: Options) : Decoder {
    override suspend fun decode(): DecodeResult {
        val bytes = result.source.source().readByteArray()
        val wanted = maxOf(options.size.width.pxOrElse { MAX_SIDE }, options.size.height.pxOrElse { MAX_SIDE })
        val image = checkNotNull(decodeUpright(bytes, wanted.coerceIn(1, MAX_SIDE))) { "Geen afbeelding." }
        val bitmap = Bitmap().apply {
            allocN32Pixels(image.width, image.height)
            image.readPixels(this, 0, 0)
            setImmutable()
        }
        image.close()
        return DecodeResult(bitmap.asImage(), isSampled = true)
    }

    class Factory : Decoder.Factory {
        override fun create(result: SourceFetchResult, options: Options, imageLoader: ImageLoader): Decoder =
            UprightDecoder(result, options)
    }

    private companion object {
        const val MAX_SIDE = 4096
    }
}

/** Voor de test van de Windows-app: de maten na rechtzetten. */
fun uprightForTest(bytes: ByteArray): Pair<Int, Int>? =
    decodeUpright(bytes, 4096)?.use { it.width to it.height }
