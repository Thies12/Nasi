package nl.nasi.app.ui.home

/** Plank [index] neemt [span] kaartkolommen op een regel. */
data class ShelfSlot(val index: Int, val span: Int)

/**
 * Zet planken met [counts] kaarten op volgorde in regels van hooguit [columns] kolommen. Past de volgende
 * plank niet meer, dan mag een latere die wel past naar voren.
 */
fun packShelves(counts: List<Int>, columns: Int): List<List<ShelfSlot>> {
    val width = columns.coerceAtLeast(1)
    val waiting = counts.mapIndexedTo(ArrayList()) { index, count -> ShelfSlot(index, count.coerceIn(1, width)) }
    val lines = ArrayList<List<ShelfSlot>>()
    while (waiting.isNotEmpty()) {
        var left = width
        val line = ArrayList<ShelfSlot>()
        val slots = waiting.iterator()
        while (slots.hasNext() && left > 0) {
            val slot = slots.next()
            if (slot.span <= left) {
                line += slot
                left -= slot.span
                slots.remove()
            }
        }
        lines += line
    }
    return lines
}
