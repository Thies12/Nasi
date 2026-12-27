package nl.nasi.app.ui.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.PosterCard

/** Een rij die je opzij schuift: video's breed (16:9), muziek en foto's vierkant. */
@Composable
fun ShelfRow(shelf: Shelf) {
    val actions = LocalActions.current
    Column(Modifier.padding(top = 20.dp)) {
        Text(
            shelf.title,
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(shelf.entries, key = { it.path.toUriString() }) { entry ->
                val video = entry.kind == FileKind.VIDEO
                PosterCard(
                    entry = entry,
                    ratio = if (video) 16f / 9f else 1f,
                    onClick = { actions.open(entry, shelf.entries) },
                    modifier = Modifier.width(if (video) 220.dp else 140.dp),
                    title = entry.name.substringBeforeLast('.'),
                )
            }
        }
    }
}
