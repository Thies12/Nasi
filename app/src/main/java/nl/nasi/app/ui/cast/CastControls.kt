package nl.nasi.app.ui.cast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import nl.nasi.app.cast.CastState
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.formatTime

private const val SKIP_MS = 10_000L

/** Titel, tijd, knoppen en volume van wat er op de tv speelt. */
@Composable
fun CastControls(state: CastState, modifier: Modifier = Modifier) {
    val cast = LocalContainer.current.cast
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.kind == null) {
            Text("Kies een video, foto of nummer om op de tv te zien.", textAlign = TextAlign.Center)
        } else {
            Text(state.title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (state.artist.isNotEmpty()) Text(state.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
        if (state.kind == FileKind.VIDEO || state.kind == FileKind.AUDIO) {
            CastScrubber()
            Buttons(state)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, Modifier.padding(end = 8.dp))
            Slider(
                value = state.volume,
                onValueChange = cast::setVolume,
                modifier = Modifier.semantics { contentDescription = "Volume van de tv" },
            )
        }
    }
}

@Composable
private fun Buttons(state: CastState) {
    val cast = LocalContainer.current.cast
    val music = state.kind == FileKind.AUDIO
    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { if (music) cast.previous() else cast.seekTo(cast.position - SKIP_MS) }) {
            if (music) Icon(Icons.Rounded.SkipPrevious, "Vorige", Modifier.size(32.dp))
            else Icon(Icons.Rounded.Replay10, "10 seconden terug", Modifier.size(32.dp))
        }
        FilledIconButton(onClick = cast::togglePlay, Modifier.size(56.dp)) {
            if (state.isPlaying) Icon(Icons.Rounded.Pause, "Pauzeren") else Icon(Icons.Rounded.PlayArrow, "Afspelen")
        }
        IconButton(onClick = { if (music) cast.next() else cast.seekTo(cast.position + SKIP_MS) }) {
            if (music) Icon(Icons.Rounded.SkipNext, "Volgende", Modifier.size(32.dp))
            else Icon(Icons.Rounded.Forward10, "10 seconden vooruit", Modifier.size(32.dp))
        }
    }
}

@Composable
private fun CastScrubber() {
    val cast = LocalContainer.current.cast
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var dragged by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            position = cast.position
            duration = cast.duration
            delay(500)
        }
    }
    val end = duration.coerceAtLeast(1).toFloat()
    val shown = if (dragging) dragged else position.toFloat()
    Column {
        Slider(
            value = shown.coerceIn(0f, end),
            onValueChange = {
                dragging = true
                dragged = it
            },
            onValueChangeFinished = {
                cast.seekTo(dragged.toLong())
                position = dragged.toLong()
                dragging = false
            },
            valueRange = 0f..end,
            modifier = Modifier.semantics { contentDescription = "Plek op de tv" },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(shown.toLong()), style = MaterialTheme.typography.labelMedium)
            Text(formatTime(duration), style = MaterialTheme.typography.labelMedium)
        }
    }
}
