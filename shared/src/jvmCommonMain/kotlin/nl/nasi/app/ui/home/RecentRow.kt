package nl.nasi.app.ui.home

import androidx.compose.foundation.lazy.rememberLazyListState
import nl.nasi.app.ui.common.RowArrows
import nl.nasi.app.ui.theme.thinBorder
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.library.trackOf
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.ui.common.LocalActions

private const val MAX_SHOWN = 12

/** Wat er onlangs geopend is van deze soort in deze share; met [only] alleen die bestanden. */
fun recentFor(progress: Progress, share: String, kind: FileKind, only: Set<NasPath>? = null): List<NasEntry> =
    progress.recent.filter { entry ->
        entry.kind == kind && entry.path.share == share && (only == null || entry.path in only)
    }.take(MAX_SHOWN)

/** Losse bestandstegels; bij video staat eronder hoe ver je was. */
@Composable
fun RecentRow(
    entries: List<NasEntry>,
    progress: Progress,
    posters: Map<NasPath, NasEntry>,
    title: String = "Laatst geopend",
) {
    val actions = LocalActions.current
    Column(Modifier.padding(top = 8.dp)) {
        Text(
            title,
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        val row = rememberLazyListState()
        RowArrows(row) {
            LazyRow(state = row, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(entries, key = { it.path.toUriString() }) { entry ->
                    val position = progress.positions[entry.path.toUriString()]
                    val done = position?.takeIf { it.durationMs > 0 }?.let { it.positionMs / it.durationMs.toFloat() }
                    RecentTile(entry, posters[entry.path], done) { actions.open(entry, entries) }
                }
            }
        }
    }
}

@Composable
private fun RecentTile(entry: NasEntry, poster: NasEntry?, progress: Float?, onClick: () -> Unit) {
    val width = when {
        poster != null -> 76.dp
        entry.kind == FileKind.VIDEO -> 170.dp
        else -> 112.dp
    }
    Column(Modifier.width(width).clip(MaterialTheme.shapes.medium).clickable(onClickLabel = "Openen", onClick = onClick)) {
        Box(
            Modifier.size(width, 100.dp)
                .border(thinBorder(), MaterialTheme.shapes.medium)
                .padding(2.dp)
                .clip(MaterialTheme.shapes.small),
        ) {
            FilePicture(poster ?: entry, Modifier.fillMaxSize())
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(5.dp),
                    drawStopIndicator = {},
                )
            }
        }
        Text(
            if (entry.kind == FileKind.AUDIO) trackOf(entry, null).title else entry.name.substringBeforeLast('.'),
            // Ruimte onderaan, anders snijdt de ronde hoek de letters af.
            Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp, bottom = 8.dp),
            style = MaterialTheme.typography.bodySmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
