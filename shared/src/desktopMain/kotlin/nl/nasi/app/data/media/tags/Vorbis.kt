package nl.nasi.app.data.media.tags

import java.util.Base64

private val NAMES = mapOf(
    "TITLE" to "title", "ARTIST" to "artist", "ALBUMARTIST" to "albumartist", "ALBUM ARTIST" to "albumartist",
    "ALBUM" to "album", "TRACKNUMBER" to "track", "DISCNUMBER" to "disc", "DATE" to "year", "YEAR" to "year",
)

/** De opmerkingen van FLAC, Ogg Vorbis en Opus, vanaf [from]. */
internal fun vorbisComments(bytes: ByteArray, from: Int, found: Found) {
    if (from + 8 > bytes.size) return
    val vendor = bytes.le32(from)
    if (vendor > bytes.size - from - 8) return
    var at = from + 4 + vendor.toInt()
    val count = minOf(bytes.le32(at), 1000L).toInt()
    at += 4
    repeat(count) {
        if (at + 4 > bytes.size) return
        val length = bytes.le32(at)
        at += 4
        if (length > bytes.size - at) return
        val text = String(bytes, at, length.toInt(), Charsets.UTF_8)
        at += length.toInt()
        val name = text.substringBefore('=', "").uppercase()
        val value = text.substringAfter('=', "")
        if (name == "METADATA_BLOCK_PICTURE") {
            runCatching { flacPicture(Base64.getMimeDecoder().decode(value), found) }
        } else {
            NAMES[name]?.let { found.text(it, value) }
        }
    }
}

/** Een plaatje zoals FLAC het bewaart. */
internal fun flacPicture(block: ByteArray, found: Found) {
    if (block.size < 32) return
    val front = block.be32(0) == 3L
    var at = 4
    fun skip(): Boolean {
        if (at + 4 > block.size) return false
        val length = block.be32(at)
        if (length > block.size - at - 4) return false
        at += 4 + length.toInt()
        return true
    }
    // Mime-type en beschrijving, dan breedte, hoogte, diepte en aantal kleuren.
    if (!skip() || !skip()) return
    at += 16
    if (at + 4 > block.size) return
    val length = block.be32(at)
    if (length <= block.size - at - 4) found.picture(block.copyOfRange(at + 4, at + 4 + length.toInt()), front)
}

internal fun readFlac(source: TagSource, start: Long, found: Found) {
    var at = start + 4
    var blocks = 0
    while (blocks++ < 128) {
        val head = source.read(at, 4)
        if (head.size < 4) return
        val type = head.u8(0) and 0x7F
        val length = head.be24(1)
        at += 4
        if (length <= MOST_TAG && (type == 0 || type == 4 || type == 6)) {
            val block = source.read(at, length)
            when {
                type == 4 -> vorbisComments(block, 0, found)
                type == 6 -> flacPicture(block, found)
                block.size >= 18 -> {
                    val rate = (block.be24(10) shr 4).toLong()
                    val samples = ((block.u8(13) and 0x0F).toLong() shl 32) or block.be32(14)
                    if (rate > 0) found.durationMs = samples * 1000 / rate
                }
            }
        }
        at += length
        if (head.u8(0) and 0x80 != 0) return
    }
}

/** De eerste twee pakketten van een Ogg-bestand: wat het is, en de opmerkingen. */
private fun oggPackets(source: TagSource): List<ByteArray> {
    val packets = mutableListOf<ByteArray>()
    var building = java.io.ByteArrayOutputStream()
    var at = 0L
    var pages = 0
    while (packets.size < 2 && pages++ < 4000 && building.size() < MOST_TAG) {
        val head = source.read(at, 27)
        if (head.size < 27 || !head.has(0, "OggS")) break
        val table = source.read(at + 27, head.u8(26))
        if (table.size < head.u8(26)) break
        val length = table.indices.sumOf { table.u8(it) }
        val body = source.read(at + 27 + table.size, length)
        var offset = 0
        for (index in table.indices) {
            val part = table.u8(index)
            if (offset + part > body.size) break
            building.write(body, offset, part)
            offset += part
            if (part < 255) {
                packets.add(building.toByteArray())
                building = java.io.ByteArrayOutputStream()
                if (packets.size == 2) break
            }
        }
        at += 27 + table.size + length
    }
    return packets
}

internal fun readOgg(source: TagSource, found: Found) {
    val packets = oggPackets(source)
    if (packets.size < 2) return
    val (id, comments) = packets
    var rate = 0L
    var skip = 0L
    if (id.has(1, "vorbis") && id.size >= 16) {
        rate = id.le32(12)
        vorbisComments(comments, 7, found)
    } else if (id.has(0, "OpusHead") && id.size >= 12) {
        // Opus telt altijd op 48 kHz; het begin wordt overgeslagen.
        rate = 48_000
        skip = (id.u8(10) or (id.u8(11) shl 8)).toLong()
        vorbisComments(comments, 8, found)
    }
    if (rate <= 0) return
    val tail = source.read(maxOf(0, source.size - 65_536), 65_536)
    for (at in tail.size - 14 downTo 0) {
        if (!tail.has(at, "OggS")) continue
        val samples = tail.le64(at + 6) - skip
        if (samples > 0) found.durationMs = samples * 1000 / rate
        return
    }
}
