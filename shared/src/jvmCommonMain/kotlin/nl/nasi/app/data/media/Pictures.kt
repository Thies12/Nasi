package nl.nasi.app.data.media

import androidx.compose.ui.graphics.ImageBitmap
import coil3.ComponentRegistry
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import java.io.File

// Plaatjes maken gaat op elk apparaat anders: Android met zijn eigen Bitmap, Windows met Skia.

/** De miniaturen van een plaatje, klaar om te bewaren. [large] alleen als erom gevraagd is. */
internal class Thumbs(val small: ByteArray, val large: ByteArray?)

/** De ingebakken miniatuur als klaar plaatje; [width] en [height] zijn de maten voor het bijsnijden. */
internal class EmbeddedThumb(val bytes: ByteArray, val width: Int, val height: Int)

/**
 * Maakt de miniaturen van [entry]: uit een foto, een videobeeld of de hoes. Null als er zeker geen plaatje is.
 * [original] is de foto als die al op het apparaat staat; anders wordt hij tijdelijk in [temp] gezet.
 * Het bestand op de NAS wordt alleen gelezen.
 */
internal expect fun makeThumbs(
    client: NasClient,
    entry: NasEntry,
    large: Boolean,
    original: File?,
    temp: File,
    isCancelled: () -> Boolean,
): Thumbs?

/** De ingebakken miniatuur, bijgesneden en rechtop gezet. */
internal expect fun embeddedThumb(preview: ExifPreview): EmbeddedThumb?

/** Een piepklein plaatje met [side] als langste zijde. */
internal expect fun tinyPicture(bytes: ByteArray, side: Int): ImageBitmap?

/** Wat de plaatjeslader op dit apparaat extra nodig heeft. */
internal expect fun ComponentRegistry.Builder.platformDecoders()
