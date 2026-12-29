package nl.nasi.desktop.music

/**
 * De volgorde waarin een wachtrij speelt, als plekken in die wachtrij. De wachtrij zelf blijft zoals hij was;
 * met shuffle begint de volgorde bij [start].
 */
fun playOrder(count: Int, start: Int, shuffle: Boolean, mix: (List<Int>) -> List<Int> = { it.shuffled() }): List<Int> {
    if (count <= 0) return emptyList()
    if (!shuffle) return (0 until count).toList()
    val first = start.coerceIn(0, count - 1)
    return listOf(first) + mix((0 until count) - first)
}
