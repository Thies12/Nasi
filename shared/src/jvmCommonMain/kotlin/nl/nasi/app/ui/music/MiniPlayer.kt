package nl.nasi.app.ui.music

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import nl.nasi.app.ui.theme.Tint

/** Balkje onderaan zolang er muziek klaarstaat. */
@Composable
fun MiniPlayer(source: PlayerSource, tint: Tint, onExpand: () -> Unit, onStop: () -> Unit) {
    MiniBar(source, tint, source.title, source.error ?: source.artist, "Speler openen", onExpand) {
        IconButton(onClick = source::togglePlay) {
            if (source.isPlaying) Icon(Icons.Rounded.Pause, "Pauzeren", tint = tint.on)
            else Icon(Icons.Rounded.PlayArrow, "Afspelen", tint = tint.on)
        }
        IconButton(onClick = source::next) { Icon(Icons.Rounded.SkipNext, "Volgende", tint = tint.on) }
        // Stoppen en de wachtrij legen; daarmee gaat ook de melding weg.
        IconButton(onClick = onStop) {
            Icon(Icons.Rounded.Close, "Speler sluiten en muziek stoppen", tint = tint.on)
        }
    }
}
