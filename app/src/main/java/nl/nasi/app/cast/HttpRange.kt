package nl.nasi.app.cast

/** Wat een Range-header vraagt van een bestand van [size] bytes. */
sealed interface ByteRange {
    /** Geen (bruikbare) Range: het hele bestand. */
    data object Whole : ByteRange
    data class Part(val first: Long, val last: Long) : ByteRange {
        val length: Long get() = last - first + 1
    }
    data object Unsatisfiable : ByteRange
}

private val SINGLE_RANGE = Regex("""bytes=(\d*)-(\d*)""")

/** Alleen één stuk. Meerdere stukken of onzin wordt genegeerd, zoals HTTP toestaat. */
fun parseRange(header: String?, size: Long): ByteRange {
    val match = header?.let { SINGLE_RANGE.matchEntire(it.trim()) } ?: return ByteRange.Whole
    val (from, to) = match.destructured
    if (from.isEmpty()) {
        if (to.isEmpty()) return ByteRange.Whole
        val tail = to.toLongOrNull() ?: Long.MAX_VALUE
        if (tail == 0L || size == 0L) return ByteRange.Unsatisfiable
        return ByteRange.Part((size - tail).coerceAtLeast(0), size - 1)
    }
    val first = from.toLongOrNull() ?: return ByteRange.Unsatisfiable
    val last = if (to.isEmpty()) size - 1 else to.toLongOrNull() ?: Long.MAX_VALUE
    if (to.isNotEmpty() && last < first) return ByteRange.Whole
    if (first >= size) return ByteRange.Unsatisfiable
    return ByteRange.Part(first, minOf(last, size - 1))
}
