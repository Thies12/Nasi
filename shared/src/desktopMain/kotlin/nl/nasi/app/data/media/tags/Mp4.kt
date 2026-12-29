package nl.nasi.app.data.media.tags

private val NAMES = mapOf(
    "\u00A9nam" to "title", "\u00A9ART" to "artist", "aART" to "albumartist", "\u00A9alb" to "album",
    "\u00A9day" to "year",
)

private class Atom(val type: String, val from: Int, val to: Int)

/** De blokken tussen [from] en [to]. */
private fun atoms(bytes: ByteArray, from: Int, to: Int): List<Atom> {
    val found = mutableListOf<Atom>()
    var at = from
    while (at + 8 <= to && found.size < 500) {
        val length = bytes.be32(at)
        if (length < 8 || length > to - at) break
        found.add(Atom(bytes.ascii(at + 4, 4), at + 8, at + length.toInt()))
        at += length.toInt()
    }
    return found
}

private fun List<Atom>.named(type: String) = firstOrNull { it.type == type }

private fun duration(bytes: ByteArray, header: Atom, found: Found) {
    if (header.to - header.from < 20) return
    val long = bytes.u8(header.from) == 1
    if (long && header.to - header.from < 32) return
    val scale = bytes.be32(header.from + if (long) 20 else 12)
    val length = if (long) bytes.be64(header.from + 24) else bytes.be32(header.from + 16)
    if (scale > 0 && length >= 0 && length < Long.MAX_VALUE / 1000) found.durationMs = length * 1000 / scale
}

private fun item(bytes: ByteArray, atom: Atom, found: Found) {
    val data = atoms(bytes, atom.from, atom.to).named("data") ?: return
    val from = data.from + 8
    if (from >= data.to) return
    val value = bytes.copyOfRange(from, data.to)
    when (atom.type) {
        "covr" -> found.picture(value, true)
        "trkn" -> if (value.size >= 4) found.text("track", value.be16(2).toString())
        "disk" -> if (value.size >= 4) found.text("disc", value.be16(2).toString())
        else -> NAMES[atom.type]?.let { found.text(it, String(value, Charsets.UTF_8)) }
    }
}

private fun movie(bytes: ByteArray, found: Found) {
    val top = atoms(bytes, 0, bytes.size)
    top.named("mvhd")?.let { duration(bytes, it, found) }
    val user = top.named("udta") ?: return
    val meta = atoms(bytes, user.from, user.to).named("meta") ?: return
    // "meta" begint met vier bytes versie voor de blokken.
    val list = atoms(bytes, meta.from + 4, meta.to).named("ilst") ?: return
    atoms(bytes, list.from, list.to).forEach { item(bytes, it, found) }
}

/** Zoekt het blok "moov" op, dat vooraan of achteraan kan staan, en leest alleen dat. */
internal fun readMp4(source: TagSource, found: Found) {
    var at = 0L
    var count = 0
    while (at + 8 <= source.size && count++ < 100) {
        val head = source.read(at, 16)
        if (head.size < 8) return
        var length = head.be32(0)
        var header = 8
        if (length == 1L && head.size >= 16) {
            length = head.be64(8)
            header = 16
        } else if (length == 0L) {
            length = source.size - at
        }
        if (length < header || length > source.size - at) return
        if (head.ascii(4, 4) == "moov") {
            if (length - header <= MOST_TAG) movie(source.read(at + header, (length - header).toInt()), found)
            return
        }
        at += length
    }
}
