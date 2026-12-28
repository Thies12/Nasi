package nl.nasi.app.ui.cast

import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.theme.Tint
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import nl.nasi.app.cast.CastState
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.music.CastSource
import nl.nasi.app.ui.music.MiniBar

/** Het balkje onderaan zolang er op de tv gespeeld wordt. */
@Composable
fun CastMini(state: CastState, tint: Tint) {
    val cast = LocalContainer.current.cast
    val music = LocalContainer.current.music
    var open by rememberSaveable { mutableStateOf(false) }
    val source = CastSource(state, cast)
    val subtitle = state.message ?: "Speelt op ${state.deviceName}"
    val title = state.title.ifEmpty { "Speelt op ${state.deviceName}" }
    MiniBar(source, tint, title, subtitle, "Bediening openen", { open = true }) {
        if (source.playable) {
            IconButton(onClick = cast::togglePlay) {
                if (state.isPlaying) Icon(Icons.Rounded.Pause, "Pauzeren", tint = tint.on)
                else Icon(Icons.Rounded.PlayArrow, "Afspelen", tint = tint.on)
            }
        }
        val label = if (state.kind == FileKind.AUDIO) "Speler sluiten en muziek stoppen" else "Stoppen met casten"
        IconButton(
            onClick = {
                // Eerst hier de wachtrij leeg, anders staat de muziek straks op de telefoon klaar.
                music.stop()
                cast.disconnect()
            },
        ) { Icon(Icons.Rounded.Close, label, tint = tint.on) }
    }
    if (open) CastDialog { open = false }
}
