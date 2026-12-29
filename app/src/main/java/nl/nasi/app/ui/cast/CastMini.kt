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
fun CastMini(state: CastState, tint: Tint, onExpand: () -> Unit) {
    val cast = LocalContainer.current.cast
    val music = LocalContainer.current.music
    var open by rememberSaveable { mutableStateOf(false) }
    val source = CastSource(state, cast)
    val idle = state.kind == null
    val hint = if (state.audioOnly) "Kies een nummer." else "Kies een nummer, film of foto."
    val subtitle = state.message ?: if (idle) hint else "Speelt op ${state.deviceName}"
    val title = if (idle) "Verbonden met ${state.deviceName}" else state.title
    // Muziek krijgt dezelfde grote cd-speler als op de telefoon.
    val songs = state.kind == FileKind.AUDIO
    MiniBar(source, tint, title, subtitle, "Bediening openen", { if (songs) onExpand() else open = true }) {
        if (source.playable) {
            IconButton(onClick = cast::togglePlay) {
                if (state.isPlaying) Icon(Icons.Rounded.Pause, "Pauzeren", tint = tint.on)
                else Icon(Icons.Rounded.PlayArrow, "Afspelen", tint = tint.on)
            }
        }
        val label = if (songs) "Speler sluiten en muziek stoppen" else "Stoppen met casten"
        IconButton(
            onClick = {
                // Eerst hier de wachtrij leeg, anders staat de muziek straks op de telefoon klaar. Een speaker
                // zet hem bij het verbreken meteen klaar, dus daar andersom.
                if (state.audioOnly) cast.disconnect()
                music.stop()
                if (!state.audioOnly) cast.disconnect()
            },
        ) { Icon(Icons.Rounded.Close, label, tint = tint.on) }
    }
    if (open) CastDialog { open = false }
}
