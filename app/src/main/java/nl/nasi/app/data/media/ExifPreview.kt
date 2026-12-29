package nl.nasi.app.data.media

/** Zoveel van het begin van een foto wordt gelezen om de ingebakken miniatuur te vinden. */
internal const val PREVIEW_BYTES = 128 * 1024

/**
 * De miniatuur die een camera in de foto zet. [orientation] is de EXIF-waarde 1 t/m 8; [width] en [height] zijn
 * de maten van de echte foto, ongedraaid, of 0 als die niet bekend zijn.
 */
internal class ExifPreview(val jpeg: ByteArray, val orientation: Int, val width: Int, val height: Int)

/** Het stuk van de miniatuur dat bij de foto hoort. */
internal data class Crop(val x: Int, val y: Int, val width: Int, val height: Int)

private const val TAG_WIDTH = 0xA002
private const val TAG_HEIGHT = 0xA003
private const val TAG_ORIENTATION = 0x0112
private const val TAG_EXIF_IFD = 0x8769
private const val TAG_THUMB_OFFSET = 0x0201
private const val TAG_THUMB_LENGTH = 0x0202
private const val TYPE_SHORT = 3

private fun ByteArray.byteAt(at: Int): Int = this[at].toInt() and 0xFF
private fun ByteArray.bigShort(at: Int): Int = byteAt(at) shl 8 or byteAt(at + 1)

/** Het TIFF-blok in een EXIF-segment, van [start] tot [end]. Buiten die grenzen is alles null. */
private class Tiff(val data: ByteArray, val start: Int, val end: Int, val little: Boolean) {
    private fun number(at: Long, size: Int): Long? {
        if (at < 0 || start + at + size > end) return null
        var value = 0L
        for (i in 0 until size) {
            val index = (start + at).toInt() + if (little) size - 1 - i else i
            value = value shl 8 or data.byteAt(index).toLong()
        }
        return value
    }

    fun short(at: Long): Long? = number(at, 2)
    fun long(at: Long): Long? = number(at, 4)

    /** De getallen van een map per tag, en waar de volgende map begint (0 als er geen is). */
    fun directory(at: Long): Pair<Map<Int, Long>, Long> {
        val count = short(at) ?: return emptyMap<Int, Long>() to 0L
        val values = HashMap<Int, Long>()
        for (i in 0 until count) {
            val entry = at + 2 + i * 12
            val tag = short(entry) ?: return values to 0L
            val value = if (short(entry + 2) == TYPE_SHORT.toLong()) short(entry + 8) else long(entry + 8)
            if (value != null) values[tag.toInt()] = value
        }
        return values to (long(at + 2 + count * 12) ?: 0L)
    }
}

private fun tiffOf(data: ByteArray, start: Int, end: Int): Tiff? {
    if (start + 8 > end) return null
    val little = when (data.bigShort(start)) {
        0x4949 -> true
        0x4D4D -> false
        else -> return null
    }
    return Tiff(data, start, end, little).takeIf { it.short(2) == 42L }
}

/** De EXIF-gegevens uit het TIFF-blok, of null als er geen hele miniatuur in zit. */
private fun previewIn(tiff: Tiff): ExifPreview? {
    val (main, next) = tiff.directory(tiff.long(4) ?: return null)
    if (next == 0L) return null
    val thumb = tiff.directory(next).first
    val offset = thumb[TAG_THUMB_OFFSET] ?: return null
    val length = thumb[TAG_THUMB_LENGTH] ?: return null
    if (length < 4 || offset + length > tiff.end - tiff.start) return null
    val from = tiff.start + offset.toInt()
    val jpeg = tiff.data.copyOfRange(from, from + length.toInt())
    if (jpeg.bigShort(0) != 0xFFD8) return null
    val details = main[TAG_EXIF_IFD]?.let { tiff.directory(it).first }.orEmpty()
    val orientation = main[TAG_ORIENTATION]?.toInt()?.takeIf { it in 1..8 } ?: 1
    return ExifPreview(jpeg, orientation, details[TAG_WIDTH]?.toInt() ?: 0, details[TAG_HEIGHT]?.toInt() ?: 0)
}

private fun isExif(data: ByteArray, at: Int): Boolean =
    at + 6 <= data.size && String(data, at, 6, Charsets.ISO_8859_1) == "Exif\u0000\u0000"

/** C4, C8 en CC zitten in dezelfde reeks maar beschrijven geen beeld. */
private fun isFrame(marker: Int): Boolean = marker in 0xC0..0xCF && marker != 0xC4 && marker != 0xC8 && marker != 0xCC

/**
 * De ingebakken miniatuur uit het begin van een JPEG. Null bij alles wat geen JPEG met een hele miniatuur is,
 * ook als het kapot of afgebroken is.
 */
internal fun exifPreview(start: ByteArray): ExifPreview? {
    if (start.size < 4 || start.bigShort(0) != 0xFFD8) return null
    var found: ExifPreview? = null
    var at = 2
    while (at + 4 <= start.size && start.byteAt(at) == 0xFF) {
        val marker = start.byteAt(at + 1)
        if (marker == 0xFF) {
            at++
            continue
        }
        // Vanaf hier komt alleen nog het beeld zelf.
        if (marker == 0xDA || marker == 0xD9) break
        val length = start.bigShort(at + 2)
        if (length < 2) break
        if (marker == 0xE1 && found == null && isExif(start, at + 4)) {
            found = tiffOf(start, at + 10, minOf(start.size, at + 2 + length))?.let(::previewIn)
        }
        if (isFrame(marker) && at + 9 <= start.size) {
            // De maten van het beeld zelf zijn betrouwbaarder dan die in de EXIF-gegevens.
            return found?.let { ExifPreview(it.jpeg, it.orientation, start.bigShort(at + 7), start.bigShort(at + 5)) }
        }
        at += 2 + length
    }
    return found
}

/**
 * Een miniatuur van 4:3 van een foto met een andere verhouding heeft zwarte randen. Dit is het midden in de
 * verhouding van de echte foto; bij onbekende maten of een verschil van hooguit 2% alles.
 */
internal fun cropFor(width: Int, height: Int, realWidth: Int, realHeight: Int): Crop {
    val all = Crop(0, 0, width, height)
    if (realWidth <= 0 || realHeight <= 0) return all
    val ratio = (width.toDouble() * realHeight) / (height.toDouble() * realWidth)
    return when {
        ratio > 1.02 -> {
            val kept = Math.round(height.toDouble() * realWidth / realHeight).toInt().coerceIn(1, width)
            Crop((width - kept) / 2, 0, kept, height)
        }
        ratio < 1 / 1.02 -> {
            val kept = Math.round(width.toDouble() * realHeight / realWidth).toInt().coerceIn(1, height)
            Crop(0, (height - kept) / 2, width, kept)
        }
        else -> all
    }
}

/** Eerst [degrees] met de klok mee draaien, daarna met [mirrored] links en rechts omwisselen. */
internal data class Turn(val degrees: Int, val mirrored: Boolean)

internal fun turnFor(orientation: Int): Turn = when (orientation) {
    2 -> Turn(0, true)
    3 -> Turn(180, false)
    4 -> Turn(180, true)
    5 -> Turn(90, true)
    6 -> Turn(90, false)
    7 -> Turn(270, true)
    8 -> Turn(270, false)
    else -> Turn(0, false)
}
