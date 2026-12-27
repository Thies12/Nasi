package nl.nasi.app.ui.music

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import nl.nasi.app.playback.MusicController
import nl.nasi.app.playback.MusicState
import nl.nasi.app.ui.common.formatTime

/** Schuifbalk met de tijd. */
@Composable
fun Scrubber(music: MusicController) {
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    var dragged by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            position = music.position
            duration = music.duration
            delay(500)
        }
    }
    val shown = if (dragging) dragged else position.toFloat()
    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = shown.coerceIn(0f, duration.coerceAtLeast(1).toFloat()),
            onValueChange = {
                dragging = true
                dragged = it
            },
            onValueChangeFinished = {
                music.seekTo(dragged.toLong())
                position = dragged.toLong()
                dragging = false
            },
            valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
            modifier = Modifier.semantics { contentDescription = "Plek in het nummer" },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val style = MaterialTheme.typography.labelMedium
            Text(formatTime(shown.toLong()), style = style)
            Text(formatTime(duration), style = style)
        }
    }
}

@Composable
fun PlayerButtons(state: MusicState, music: MusicController, big: Boolean = false) {
    val skip = if (big) 48.dp else 36.dp
    val main = if (big) 56.dp else 40.dp
    val accent = MaterialTheme.colorScheme.primary
    val plain = MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = music::toggleShuffle) {
            Icon(
                Icons.Rounded.Shuffle,
                if (state.shuffle) "Shuffle staat aan" else "Shuffle staat uit",
                tint = if (state.shuffle) accent else plain,
            )
        }
        IconButton(onClick = music::previous, Modifier.size(skip + 16.dp)) { Icon(Icons.Rounded.SkipPrevious, "Vorige", Modifier.size(skip)) }
        FilledIconButton(onClick = music::togglePlay, Modifier.size(if (big) 96.dp else 68.dp)) {
            if (state.isPlaying) {
                Icon(Icons.Rounded.Pause, "Pauzeren", Modifier.size(main))
            } else {
                Icon(Icons.Rounded.PlayArrow, "Afspelen", Modifier.size(main))
            }
        }
        IconButton(onClick = music::next, Modifier.size(skip + 16.dp)) { Icon(Icons.Rounded.SkipNext, "Volgende", Modifier.size(skip)) }
        IconButton(onClick = music::nextRepeatMode) {
            when (state.repeatMode) {
                Player.REPEAT_MODE_ONE -> Icon(Icons.Rounded.RepeatOne, "Herhaalt dit nummer", tint = accent)
                Player.REPEAT_MODE_ALL -> Icon(Icons.Rounded.Repeat, "Herhaalt de lijst", tint = accent)
                else -> Icon(Icons.Rounded.Repeat, "Herhalen staat uit")
            }
        }
    }
}
