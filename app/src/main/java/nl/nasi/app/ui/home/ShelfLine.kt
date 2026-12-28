package nl.nasi.app.ui.home

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SMALLEST_CARD = 170.dp
private val LARGEST_CARD = 260.dp
private val CARD_GAP = 14.dp
private val SIDES = 32.dp

/** Zoveel kaartkolommen passen er op een breed scherm. */
internal fun shelfColumns(width: Dp): Int = ((width - 16.dp) / (SMALLEST_CARD + 20.dp)).toInt().coerceAtLeast(1)

/** Eén regel planken naast elkaar; de kaarten worden zo breed dat de regel gevuld is. */
@Composable
internal fun ShelfLine(line: List<ShelfSlot>, shelves: List<FolderShelf>, kind: HomeKind, width: Dp, columns: Int) {
    val first = shelves[line.first().index]
    if (line.size == 1 && first.items.size > columns) {
        // Deze plank schuift opzij; een stukje van de volgende kaart laat dat zien.
        val card = minOf((width - 16.dp - CARD_GAP * columns) / (columns + 0.3f), LARGEST_CARD)
        ShelfSection(first, kind, Modifier.fillMaxWidth(), card, titleLines = 1)
        return
    }
    val used = line.sumOf { it.span }
    var spent = 0.dp
    line.forEach { spent += SIDES + CARD_GAP * (it.span - 1) }
    val card = minOf((width - spent) / used, LARGEST_CARD)
    Row(Modifier.fillMaxWidth()) {
        line.forEach { slot ->
            val section = card * slot.span + CARD_GAP * (slot.span - 1) + SIDES
            ShelfSection(shelves[slot.index], kind, Modifier.width(section), card, titleLines = 1)
        }
    }
}
