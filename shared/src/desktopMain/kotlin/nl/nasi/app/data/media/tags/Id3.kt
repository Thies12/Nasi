package nl.nasi.app.data.media.tags

private val NAMES = mapOf(
    "TIT2" to "title", "TT2" to "title", "TPE1" to "artist", "TP1" to "artist", "TPE2" to "albumartist",
    "TP2" to "albumartist", "TALB" to "album", "TAL" to "album", "TRCK" to "track", "TRK" to "track",
    "TPOS" to "disc", "TPA" to "disc", "TYER" to "year", "TYE" to "year", "TDRC" to "year",
)

private fun ByteArray.syncSafe(at: Int): Int =
    ((u8(at) and 0x7F) shl 21) or ((u8(at + 1) and 0x7F) shl 14) or ((u8(at + 2) and 0x7F) shl 7) or (u8(at + 3) and 0x7F)

/** Haalt de ingevoegde nullen na 0xFF weer weg. */
private fun ByteArray.resynchronised(): ByteArray {
    val out = ByteArray(size)
    var length = 0
    var previous = 0
    for (byte in this) {
        val value = byte.toInt() and 0xFF
        if (!(previous == 0xFF && value == 0)) out[length++] = byte
        previous = value
    }
    return out.copyOf(length)
}

private fun decode(bytes: ByteArray, from: Int, encoding: Int): String {
    val charset = when (encoding) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charsets.ISO_8859_1
    }
    return String(bytes, from, bytes.size - from, charset)
}

/** Waar de tekst na [from] ophoudt: achter de afsluitende nul. */
private fun after(bytes: ByteArray, from: Int, wide: Boolean): Int {
    var at = from
    val step = if (wide) 2 else 1
    while (at + step <= bytes.size) {
        if (bytes[at] == 0.toByte() && (!wide || bytes[at + 1] == 0.toByte())) return at + step
        at += step
    }
    return bytes.size
}

private fun picture(frame: ByteArray, old: Boolean, found: Found) {
    val encoding = frame.u8(0)
    // Versie 2.2 heeft drie letters ("JPG"), later een mime-type met een nul erachter.
    var at = if (old) 4 else after(frame, 1, false)
    val front = frame.u8(at) == 3
    at = after(frame, at + 1, encoding == 1 || encoding == 2)
    if (at < frame.size) found.picture(frame.copyOfRange(at, frame.size), front)
}

private fun frames(body: ByteArray, version: Int, unsynced: Boolean, found: Found) {
    val header = if (version == 2) 6 else 10
    val idLength = if (version == 2) 3 else 4
    var at = 0
    var count = 0
    while (at + header <= body.size && count++ < 1000) {
        val id = body.ascii(at, idLength)
        if (id.first() == '\u0000') break
        val length = when (version) {
            2 -> body.be24(at + 3)
            3 -> body.be32(at + 4).toInt()
            else -> body.syncSafe(at + 4)
        }
        val flags = if (version == 2) 0 else body.be16(at + 8)
        at += header
        if (length <= 0 || length > body.size - at) break
        var frame = body.copyOfRange(at, at + length)
        at += length
        // Ingepakte en versleutelde stukken laten we liggen.
        val packed = if (version == 4) flags and 0x000C else flags and 0x00C0
        if (packed != 0) continue
        if (version == 4) {
            if (flags and 0x0001 != 0) frame = frame.copyOfRange(minOf(4, frame.size), frame.size)
            if (unsynced || flags and 0x0002 != 0) frame = frame.resynchronised()
        }
        if (frame.size < 2) continue
        if (id == "APIC" || id == "PIC") runCatching { picture(frame, version == 2, found) }
        else NAMES[id]?.let { found.text(it, decode(frame, 1, frame.u8(0))) }
    }
}

/** Leest het ID3v2-blok aan het begin; geeft terug hoe lang het is, of 0. */
internal fun readId3v2(source: TagSource, found: Found): Long {
    val head = source.read(0, 10)
    if (head.size < 10 || !head.has(0, "ID3")) return 0
    val version = head.u8(3)
    val flags = head.u8(5)
    val length = head.syncSafe(6)
    val total = 10L + length + if (flags and 0x10 != 0) 10 else 0
    if (version !in 2..4 || length !in 1..MOST_TAG) return total
    var body = source.read(10, length)
    val unsynced = flags and 0x80 != 0
    if (unsynced && version < 4) body = body.resynchronised()
    if (flags and 0x40 != 0 && version > 2 && body.size > 4) {
        val extended = if (version == 3) body.be32(0).toInt() + 4 else body.syncSafe(0)
        if (extended in 0..body.size) body = body.copyOfRange(extended, body.size)
    }
    frames(body, version, unsynced, found)
    return total
}

/** Het oude blok van 128 bytes aan het eind; vult alleen aan. */
internal fun readId3v1(source: TagSource, found: Found) {
    val tail = source.read(source.size - 128, 128)
    if (tail.size < 128 || !tail.has(0, "TAG")) return
    found.text("title", tail.ascii(3, 30))
    found.text("artist", tail.ascii(33, 30))
    found.text("album", tail.ascii(63, 30))
    found.text("year", tail.ascii(93, 4))
    if (tail.u8(125) == 0 && tail.u8(126) != 0) found.text("track", tail.u8(126).toString())
}
