package nl.nasi.app.ui.open

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.library.Track
import nl.nasi.app.ui.theme.Tint

/** Compacte nummerlijst van een album; het nummer in de carrousel is gemarkeerd. */
@Composable
fun TrackList(
    tracks: List<Track>,
    current: Int,
    tint: Tint,
    modifier: Modifier = Modifier,
    grow: Boolean = false,
    onPick: (Int) -> Unit,
) {
    val list = rememberLazyListState()
    LaunchedEffect(current) { list.animateScrollToItem((current - 1).coerceAtLeast(0)) }
    BoxWithConstraints(modifier) {
        // Zijn er weinig nummers, dan worden de regels ruimer.
        val tall = if (grow) (maxHeight / tracks.size.coerceAtLeast(1)).coerceIn(48.dp, 88.dp) else 48.dp
        LazyColumn(Modifier.fillMaxSize(), state = list) {
            itemsIndexed(tracks) { index, track ->
                val here = index == current
                val color = if (here) tint.onSecond else tint.on
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (here) tint.second else tint.base)
                        .clickable { onPick(index) }
                        .semantics { selected = here }
                        .heightIn(min = tall)
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${track.number ?: (index + 1)}", Modifier.width(36.dp), color = color, style = MaterialTheme.typography.labelLarge)
                    Text(track.title, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
