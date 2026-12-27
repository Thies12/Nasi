package nl.nasi.app.ui.music

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Thumbnail

/** Balkje onderaan zolang er muziek klaarstaat. */
@Composable
fun MiniPlayer(onExpand: () -> Unit) {
    val music = LocalContainer.current.music
    val state by music.state.collectAsStateWithLifecycle()
    val song = state.current ?: return
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.End))
                .clickable(onClickLabel = "Speler openen", onClick = onExpand)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Thumbnail(song, Modifier.size(48.dp).clip(MaterialTheme.shapes.small))
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val second = state.error ?: state.artist
                if (second.isNotEmpty()) {
                    Text(
                        second,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.error != null) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = music::togglePlay) {
                if (state.isPlaying) Icon(Icons.Rounded.Pause, "Pauzeren") else Icon(Icons.Rounded.PlayArrow, "Afspelen")
            }
            IconButton(onClick = music::next) { Icon(Icons.Rounded.SkipNext, "Volgende") }
        }
    }
}
