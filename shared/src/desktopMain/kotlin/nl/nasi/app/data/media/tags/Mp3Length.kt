package nl.nasi.app.data.media.tags

private val RATES_1 = intArrayOf(0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 0)
private val RATES_2 = intArrayOf(0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160, 0)
private val SAMPLE_RATES = intArrayOf(44100, 48000, 32000, 0)

/** De duur van een mp3: uit de telling van de inpakker, anders geschat uit de bitsnelheid. */
internal fun mp3Length(source: TagSource, start: Long, found: Found) {
    val bytes = source.read(start, 8192)
    var at = 0
    while (at + 4 <= bytes.size) {
        if (bytes.u8(at) == 0xFF && bytes.u8(at + 1) and 0xE0 == 0xE0 && frame(source, start, bytes, at, found)) return
        at++
    }
}

/** Waar als hier een geldig stukje geluid (laag III) begint. */
private fun frame(source: TagSource, start: Long, bytes: ByteArray, at: Int, found: Found): Boolean {
    val version = (bytes.u8(at + 1) shr 3) and 3
    val layer = (bytes.u8(at + 1) shr 1) and 3
    val rateIndex = bytes.u8(at + 2) shr 4
    val sampleIndex = (bytes.u8(at + 2) shr 2) and 3
    if (version == 1 || layer != 1) return false
    val kilobits = (if (version == 3) RATES_1 else RATES_2)[rateIndex]
    var sampleRate = SAMPLE_RATES[sampleIndex]
    if (kilobits == 0 || sampleRate == 0) return false
    if (version == 2) sampleRate /= 2
    if (version == 0) sampleRate /= 4
    val mono = bytes.u8(at + 3) shr 6 == 3
    val side = if (version == 3) (if (mono) 17 else 32) else (if (mono) 9 else 17)
    val xing = at + 4 + side
    val counted = xing + 12 <= bytes.size && (bytes.has(xing, "Xing") || bytes.has(xing, "Info")) &&
        bytes.u8(xing + 7) and 1 != 0
    found.durationMs = if (counted) {
        bytes.be32(xing + 8) * (if (version == 3) 1152 else 576) * 1000 / sampleRate
    } else {
        (source.size - start - at) * 8 / kilobits
    }
    return true
}
