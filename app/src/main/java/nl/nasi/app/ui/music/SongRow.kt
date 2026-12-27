package nl.nasi.app.ui.music

import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.data.library.trackOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.Thumbnail

@Composable
fun SongRow(song: NasEntry, isCurrent: Boolean, onClick: () -> Unit) {
    val tags by LocalContainer.current.tags.tags.collectAsStateWithLifecycle()
    val title = trackOf(song, tags[song.path.toUriString()]).title
    ListItem(
        headlineContent = {
            Text(
                title,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingContent = { Thumbnail(song, Modifier.size(52.dp).clip(MaterialTheme.shapes.small)) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
