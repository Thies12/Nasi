package nl.nasi.desktop.video

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.library.Episode
import nl.nasi.app.ui.common.formatTime
import nl.nasi.app.ui.open.OpenTopBar
import nl.nasi.app.ui.theme.Retro

private val SHADE = Color.Black.copy(alpha = 0.6f)

/** Balk boven en onder over het beeld; [onOver] meldt dat de muis erop staat, dan blijft hij. */
@Composable
fun VideoControls(
    video: DesktopVideo,
    state: VideoState,
    title: String,
    onNext: (() -> Unit)?,
    shown: Boolean,
    fullscreen: Boolean,
    onBack: () -> Unit,
    onFullscreen: () -> Unit,
    onMenu: (Boolean) -> Unit,
    onOver: (Boolean) -> Unit,
    onTouch: () -> Unit,
) {
    AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(SHADE).hovered(onOver)) {
                OpenTopBar(title, Retro.Cream, onBack)
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(SHADE).hovered(onOver)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                TimeBar(video, state, onTouch)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Volume(video, state)
                    }
                    Transport(video, state, onNext)
                    Row(Modifier.weight(1f), Arrangement.End, Alignment.CenterVertically) {
                        if (state.audio.size > 1) {
                            TrackMenu(Icons.Rounded.Translate, "Geluidsspoor", state.audio, null, onMenu) {
                                if (it != null) video.chooseAudio(it)
                            }
                        }
                        if (state.subtitles.isNotEmpty()) {
                            TrackMenu(Icons.Rounded.Subtitles, "Ondertiteling", state.subtitles, "Uit", onMenu) {
                                video.chooseSubtitle(it)
                            }
                        }
                        IconButton(onClick = onFullscreen) {
                            val icon = if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen
                            Icon(icon, if (fullscreen) "Volledig scherm uit" else "Volledig scherm", tint = Retro.Cream)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.hovered(onOver: (Boolean) -> Unit): Modifier =
    onPointerEvent(PointerEventType.Enter) { onOver(true) }.onPointerEvent(PointerEventType.Exit) { onOver(false) }

@Composable
private fun Transport(video: DesktopVideo, state: VideoState, onNext: (() -> Unit)?) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { video.skip(-SKIP_MS) }) {
            Icon(Icons.Rounded.Replay10, "10 seconden terug", Modifier.size(32.dp), Retro.Cream)
        }
        FilledIconButton(
            onClick = video::togglePlay,
            modifier = Modifier.size(64.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Retro.Orange, contentColor = Retro.Ink),
        ) {
            if (state.playing) Icon(Icons.Rounded.Pause, "Pauzeren", Modifier.size(40.dp))
            else Icon(Icons.Rounded.PlayArrow, "Afspelen", Modifier.size(40.dp))
        }
        IconButton(onClick = { video.skip(SKIP_MS) }) {
            Icon(Icons.Rounded.Forward10, "10 seconden vooruit", Modifier.size(32.dp), Retro.Cream)
        }
        if (onNext != null) {
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, "Volgende aflevering", Modifier.size(32.dp), Retro.Cream)
            }
        }
    }
}

private val sliderColors
    @Composable get() = SliderDefaults.colors(
        thumbColor = Retro.Orange,
        activeTrackColor = Retro.Orange,
        inactiveTrackColor = Retro.Cream.copy(alpha = 0.3f),
    )

@Composable
private fun TimeBar(video: DesktopVideo, state: VideoState, onTouch: () -> Unit) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    val end = state.durationMs.coerceAtLeast(1).toFloat()
    val shown = (dragged ?: state.positionMs.toFloat()).coerceIn(0f, end)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(formatTime(shown.toLong()), color = Retro.Cream, style = MaterialTheme.typography.labelMedium)
        Slider(
            value = shown,
            onValueChange = {
                dragged = it
                onTouch()
            },
            onValueChangeFinished = {
                dragged?.let { video.seekTo(it.toLong()) }
                dragged = null
            },
            valueRange = 0f..end,
            colors = sliderColors,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp).semantics {
                contentDescription = "Plek in de video"
            },
        )
        Text(formatTime(state.durationMs), color = Retro.Cream, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Volume(video: DesktopVideo, state: VideoState) {
    var before by remember { mutableStateOf(1f) }
    IconButton(onClick = {
        if (state.volume > 0f) {
            before = state.volume
            video.setVolume(0f)
        } else {
            video.setVolume(before)
        }
    }) {
        val icon = if (state.volume > 0f) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff
        Icon(icon, if (state.volume > 0f) "Geluid uit" else "Geluid aan", tint = Retro.Cream)
    }
    Spacer(Modifier.width(4.dp))
    Slider(
        value = state.volume,
        onValueChange = video::setVolume,
        colors = sliderColors,
        modifier = Modifier.width(120.dp).semantics { contentDescription = "Volume" },
    )
}

/** Keuze uit sporen; met [off] kan het ook uit. */
@Composable
private fun TrackMenu(
    icon: ImageVector,
    label: String,
    tracks: List<MediaTrack>,
    off: String?,
    onMenu: (Boolean) -> Unit,
    choose: (Int?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    fun show(value: Boolean) {
        open = value
        onMenu(value)
    }
    Box {
        IconButton(onClick = { show(true) }) { Icon(icon, label, tint = Retro.Cream) }
        DropdownMenu(open, onDismissRequest = { show(false) }) {
            @Composable
            fun item(text: String, selected: Boolean, id: Int?) = DropdownMenuItem(
                text = { Text(text) },
                leadingIcon = { if (selected) Icon(Icons.Rounded.Check, "Gekozen") },
                onClick = {
                    choose(id)
                    show(false)
                },
            )
            if (off != null) item(off, tracks.none { it.selected }, null)
            tracks.forEach { item(it.name, it.selected, it.id) }
        }
    }
}

/** Aan het eind van een aflevering. */
@Composable
fun NextCard(next: Episode, modifier: Modifier, onPlay: () -> Unit) {
    Button(
        onClick = onPlay,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = Retro.Orange, contentColor = Retro.Ink),
    ) {
        Icon(Icons.Rounded.SkipNext, null, Modifier.padding(end = 8.dp))
        Text("Volgende aflevering: ${next.title ?: "seizoen ${next.season}, aflevering ${next.number}"}")
    }
}
