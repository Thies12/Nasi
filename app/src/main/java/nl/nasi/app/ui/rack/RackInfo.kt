package nl.nasi.app.ui.rack

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Titel, ondertitel en de knoppen onder de bak. [compact] zet alles naast elkaar bij weinig hoogte. */
@Composable
fun RackInfo(item: RackItem, compact: Boolean, onOpen: () -> Unit, onPlay: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (compact) 4.dp else 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            item.title,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (compact) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Lines(item, Modifier.weight(1f), Alignment.Start)
                OutlinedButton(onClick = onOpen, modifier = Modifier.heightIn(min = 48.dp)) { Text("Openen") }
                FilledIconButton(onClick = onPlay, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.PlayArrow, "Afspelen")
                }
            }
        } else {
            Lines(item, Modifier, Alignment.CenterHorizontally)
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedButton(onClick = onOpen, modifier = Modifier.heightIn(min = 52.dp)) { Text("Openen") }
                Button(onClick = onPlay, modifier = Modifier.heightIn(min = 52.dp)) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Text("Afspelen")
                }
            }
        }
    }
}

/** Onder de kop: bij muziek het album met het aantal nummers eronder. */
@Composable
private fun Lines(item: RackItem, modifier: Modifier, align: Alignment.Horizontal) {
    Column(modifier, horizontalAlignment = align) {
        val color = MaterialTheme.colorScheme.onBackground
        if (item.subtitle.isNotEmpty()) {
            Text(
                item.subtitle,
                color = color,
                style = MaterialTheme.typography.titleMedium,
                textAlign = if (align == Alignment.CenterHorizontally) TextAlign.Center else TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.detail.isNotEmpty()) Text(item.detail, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}
