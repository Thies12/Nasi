package nl.nasi.app.ui.music

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.SongDivider
import nl.nasi.app.ui.theme.Tint

/** De kleur van het nummerpaneel: dieper dan de speler, of lichter als er donkere tekst op staat. */
fun queueColor(tint: Tint): Color = lerp(tint.base, if (tint.on == Retro.Ink) Color.White else Color.Black, 0.3f)

/** Kop "Nummers" met shuffle en herhalen, en daaronder de wachtrij. */
@Composable
fun QueueList(source: PlayerSource, tint: Tint, modifier: Modifier = Modifier) {
    val list = rememberLazyListState((source.index - 2).coerceAtLeast(0))
    LaunchedEffect(source.index) {
        val visible = list.layoutInfo.visibleItemsInfo
        val inside = visible.drop(1).dropLast(1).any { it.index == source.index }
        if (visible.isNotEmpty() && !inside) list.animateScrollToItem((source.index - 2).coerceAtLeast(0))
    }
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Nummers",
                Modifier.weight(1f).semantics { heading() },
                color = tint.on,
                style = MaterialTheme.typography.titleLarge,
            )
            source.modes?.let {
                ShuffleButton(it, tint)
                RepeatButton(it, tint)
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list) {
            itemsIndexed(source.queue) { index, entry ->
                if (index > 0) SongDivider(tint.on, start = 74.dp, end = 18.dp)
                QueueRow(entry, isCurrent = index == source.index, tint) { source.playAt(index) }
            }
        }
    }
}

/** De nummers in een paneel van onderen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(source: PlayerSource, tint: Tint, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = queueColor(tint),
        contentColor = tint.on,
    ) {
        QueueList(source, tint, Modifier.fillMaxHeight(0.75f))
    }
}
