package nl.nasi.app.ui.start

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.follow
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.Thumbnail

/** Kleine tegels met wat je het laatst opende, twee (of drie) naast elkaar. */
@Composable
fun QuickTiles(items: List<UiItem>) {
    val actions = LocalActions.current
    BoxWithConstraints {
        val columns = if (maxWidth >= 600.dp) 3 else 2
        Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { item ->
                        Row(
                            Modifier.weight(1f).heightIn(min = 56.dp).clip(MaterialTheme.shapes.small)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .clickable { actions.follow(item.target) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            item.cover?.let { Thumbnail(it, Modifier.size(56.dp)) }
                            Text(
                                item.title,
                                Modifier.padding(horizontal = 8.dp),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
