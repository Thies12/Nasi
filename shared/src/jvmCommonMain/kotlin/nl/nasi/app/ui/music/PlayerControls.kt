package nl.nasi.app.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.nasi.app.playback.RepeatMode
import nl.nasi.app.ui.theme.Tint

/** Shuffle, vorige, afspelen, volgende en de nummers. */
@Composable
fun TransportButtons(source: PlayerSource, tint: Tint, onList: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val modes = source.modes
        // Een lege plek houdt de grote knop in het midden.
        if (modes != null) ShuffleButton(modes, tint) else Spacer(Modifier.size(48.dp))
        SkipButton(source, tint, forward = false)
        PlayButton(source, tint)
        SkipButton(source, tint, forward = true)
        if (onList != null) {
            IconButton(onClick = onList) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Nummers", tint = tint.on) }
        } else {
            Spacer(Modifier.size(48.dp))
        }
    }
}

@Composable
private fun PlayButton(source: PlayerSource, tint: Tint) {
    FilledIconButton(
        onClick = source::togglePlay,
        modifier = Modifier.size(72.dp),
        colors = IconButtonDefaults.filledIconButtonColors(containerColor = tint.on, contentColor = tint.base),
    ) {
        if (source.isPlaying) {
            Icon(Icons.Rounded.Pause, "Pauzeren", Modifier.size(38.dp))
        } else {
            Icon(Icons.Rounded.PlayArrow, "Afspelen", Modifier.size(38.dp))
        }
    }
}

@Composable
private fun SkipButton(source: PlayerSource, tint: Tint, forward: Boolean) {
    val icon = when {
        source.skips -> if (forward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10
        else -> if (forward) Icons.Rounded.SkipNext else Icons.Rounded.SkipPrevious
    }
    val label = when {
        source.skips -> if (forward) "10 seconden vooruit" else "10 seconden terug"
        else -> if (forward) "Volgende" else "Vorige"
    }
    IconButton(onClick = if (forward) source::next else source::previous) {
        Icon(icon, label, Modifier.size(32.dp), tint.on)
    }
}

@Composable
fun ShuffleButton(modes: PlayModes, tint: Tint) {
    val label = if (modes.shuffle) "Shuffle staat aan" else "Shuffle staat uit"
    ModeButton(Icons.Rounded.Shuffle, label, modes.shuffle, tint, modes.toggleShuffle)
}

@Composable
fun RepeatButton(modes: PlayModes, tint: Tint) {
    val label = when (modes.repeatMode) {
        RepeatMode.ONE -> "Herhaalt dit nummer"
        RepeatMode.ALL -> "Herhaalt de lijst"
        else -> "Herhalen staat uit"
    }
    val icon = if (modes.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat
    ModeButton(icon, label, modes.repeatMode != RepeatMode.OFF, tint, modes.nextRepeat)
}

/** Staat hij aan, dan een rondje in de tweede kleur. */
@Composable
private fun ModeButton(icon: ImageVector, label: String, on: Boolean, tint: Tint, onClick: () -> Unit) {
    IconButton(onClick = onClick, Modifier.background(if (on) tint.second else Color.Transparent, CircleShape)) {
        Icon(icon, label, tint = if (on) tint.onSecond else tint.on)
    }
}

/** De naam van de tv of speaker en het volume. */
@Composable
fun TvRow(tv: TvInfo, tint: Tint) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (tv.speaker) Icons.Rounded.Speaker else Icons.Rounded.Tv, null, Modifier.padding(end = 8.dp).size(20.dp), tint = tint.on)
            Text("Speelt op ${tv.deviceName}", color = tint.on, style = MaterialTheme.typography.labelLarge)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.padding(end = 8.dp), tint = tint.on)
            Slider(
                value = tv.volume,
                onValueChange = tv.setVolume,
                colors = SliderDefaults.colors(
                    thumbColor = tint.on,
                    activeTrackColor = tint.on,
                    inactiveTrackColor = tint.on.copy(alpha = 0.3f),
                ),
                modifier = Modifier.semantics { contentDescription = if (tv.speaker) "Volume van de speaker" else "Volume van de tv" },
            )
        }
    }
}

/** Volume van Nasi zelf. */
@Composable
fun VolumeRow(volume: VolumeControl, tint: Tint) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.padding(end = 8.dp), tint = tint.on)
        Slider(
            value = volume.level,
            onValueChange = volume.set,
            colors = SliderDefaults.colors(
                thumbColor = tint.on,
                activeTrackColor = tint.on,
                inactiveTrackColor = tint.on.copy(alpha = 0.3f),
            ),
            modifier = Modifier.semantics { contentDescription = "Volume" },
        )
    }
}
