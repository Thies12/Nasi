package nl.nasi.app.data.media.tags

import nl.nasi.app.data.library.TrackTags

/** Meer dan dit lezen we nooit voor de gegevens uit een bestand. */
internal const val MOST_TAG = 16 * 1024 * 1024
internal const val MOST_PICTURE = 10 * 1024 * 1024

/** Wat in een muziekbestand staat, met de ingebakken hoes als die er is. */
class AudioInfo(val tags: TrackTags, val cover: ByteArray?)

/** Een bestand waaruit stukjes gelezen worden. */
class TagSource(val size: Long, private val load: (position: Long, length: Int) -> ByteArray) {
    /** Tot [length] bytes vanaf [position]; korter aan het einde. */
    fun read(position: Long, length: Int): ByteArray {
        if (position < 0 || position >= size || length <= 0) return ByteArray(0)
        return load(position, minOf(length.toLong(), size - position).toInt())
    }
}

/** Wat de lezers onderweg verzamelen; lege teksten tellen niet, het eerste wint. */
internal class Found {
    var title: String? = null
    var artist: String? = null
    var albumArtist: String? = null
    var album: String? = null
    var track: Int? = null
    var disc: Int? = null
    var year: Int? = null
    var durationMs: Long? = null
    var cover: ByteArray? = null
    private var frontCover = false

    fun text(name: String, value: String) {
        val clean = value.substringBefore('\u0000').trim().take(500)
        if (clean.isEmpty()) return
        when (name) {
            "title" -> title = title ?: clean
            "artist" -> artist = artist ?: clean
            "albumartist" -> albumArtist = albumArtist ?: clean
            "album" -> album = album ?: clean
            "track" -> track = track ?: number(clean)
            "disc" -> disc = disc ?: number(clean)
            "year" -> year = year ?: clean.take(4).toIntOrNull()?.takeIf { it in 1900..2100 }
        }
    }

    /** "3/12" is nummer 3. */
    private fun number(text: String): Int? = text.substringBefore('/').trim().toIntOrNull()?.takeIf { it > 0 }

    /** De voorkant gaat voor op andere plaatjes. */
    fun picture(bytes: ByteArray, front: Boolean) {
        if (bytes.isEmpty() || bytes.size > MOST_PICTURE) return
        if (cover == null || (front && !frontCover)) {
            cover = bytes
            frontCover = front
        }
    }

    fun result() = AudioInfo(
        TrackTags(0, 0, title, artist, albumArtist, album, track, disc, year, durationMs?.takeIf { it > 0 }),
        cover,
    )
}

internal fun ByteArray.u8(at: Int): Int = this[at].toInt() and 0xFF
internal fun ByteArray.be16(at: Int): Int = (u8(at) shl 8) or u8(at + 1)
internal fun ByteArray.be24(at: Int): Int = (u8(at) shl 16) or be16(at + 1)
internal fun ByteArray.be32(at: Int): Long = (u8(at).toLong() shl 24) or be24(at + 1).toLong()
internal fun ByteArray.be64(at: Int): Long = (be32(at) shl 32) or be32(at + 4)
internal fun ByteArray.le32(at: Int): Long =
    u8(at).toLong() or (u8(at + 1).toLong() shl 8) or (u8(at + 2).toLong() shl 16) or (u8(at + 3).toLong() shl 24)
internal fun ByteArray.le64(at: Int): Long = le32(at) or (le32(at + 4) shl 32)
internal fun ByteArray.ascii(at: Int, length: Int): String = String(this, at, length, Charsets.ISO_8859_1)

internal fun ByteArray.has(at: Int, text: String): Boolean =
    at >= 0 && at + text.length <= size && ascii(at, text.length) == text
