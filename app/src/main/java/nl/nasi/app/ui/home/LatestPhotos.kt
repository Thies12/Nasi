package nl.nasi.app.ui.home

import nl.nasi.app.ui.theme.thinBorder
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.common.Thumbnail

private val TILE = 150.dp
private const val ROWS = 2

/** Twee regels met de nieuwste foto's, die de hele breedte vullen. */
@Composable
internal fun LatestPhotos(photos: List<NasEntry>, origin: Origin, width: Dp) {
    val columns = ((width - 20.dp) / (TILE + 12.dp)).toInt().coerceAtLeast(2)
    val shown = photos.take(columns * ROWS)
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Laatste foto's", Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        shown.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { PhotoSquare(it, shown, origin, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun PhotoSquare(entry: NasEntry, all: List<NasEntry>, origin: Origin, modifier: Modifier) {
    val actions = LocalActions.current
    Box(
        modifier.aspectRatio(1f).clip(MaterialTheme.shapes.medium)
            .clickable(onClickLabel = "Bekijken") { actions.open(entry, all, origin) }
            .semantics { contentDescription = entry.name },
    ) {
        Thumbnail(entry, Modifier.fillMaxSize())
        Box(Modifier.fillMaxWidth().aspectRatio(1f).border(thinBorder(), MaterialTheme.shapes.medium))
    }
}
