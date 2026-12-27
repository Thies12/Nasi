package nl.nasi.app.ui.cast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.cast.CastState
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.LocalContainer

/** Het balkje onderaan zolang er op de tv gespeeld wordt. */
@Composable
fun CastMini(state: CastState) {
    val cast = LocalContainer.current.cast
    var open by rememberSaveable { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            Modifier
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.End))
                .clickable(onClickLabel = "Bediening openen") { open = true }
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.CastConnected, null, Modifier.padding(12.dp), tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text("Speelt op ${state.deviceName}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                val second = state.message ?: state.title
                if (second.isNotEmpty()) {
                    Text(
                        second,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (state.kind == FileKind.VIDEO || state.kind == FileKind.AUDIO) {
                IconButton(onClick = cast::togglePlay) {
                    if (state.isPlaying) Icon(Icons.Rounded.Pause, "Pauzeren") else Icon(Icons.Rounded.PlayArrow, "Afspelen")
                }
            }
            IconButton(onClick = cast::disconnect) { Icon(Icons.Rounded.Close, "Stoppen met casten") }
        }
    }
    if (open) CastDialog { open = false }
}
