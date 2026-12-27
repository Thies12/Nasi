package nl.nasi.app.ui.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.browse.ItemTile
import nl.nasi.app.ui.common.LocalActions

/** Een rij die je opzij schuift: video's breed (16:9), de rest vierkant. */
@Composable
fun ShelfRow(shelf: Shelf) {
    val actions = LocalActions.current
    Column(Modifier.padding(top = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                shelf.title,
                Modifier.weight(1f).padding(horizontal = 16.dp).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            TextButton(onClick = { actions.openPage(shelf.route) }) { Text("Alles tonen") }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(shelf.items, key = { it.key }) { item ->
                ItemTile(item, if (shelf.wide) 16f / 9f else 1f, Modifier.width(if (shelf.wide) 200.dp else 132.dp))
            }
        }
    }
}
