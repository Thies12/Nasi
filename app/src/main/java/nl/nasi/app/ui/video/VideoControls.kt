package nl.nasi.app.ui.video

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import nl.nasi.app.ui.cast.CastButton
import nl.nasi.app.ui.common.formatTime
import nl.nasi.app.ui.open.OpenTopBar
import nl.nasi.app.ui.theme.Retro

private const val HIDE_AFTER_MS = 3_000L
private val SHADE = Color.Black.copy(alpha = 0.6f)

private fun toggle(player: Player) {
    if (player.playWhenReady && player.playbackState != Player.STATE_ENDED && player.playbackState != Player.STATE_IDLE) {
        player.pause()
    } else {
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
        player.play()
    }
}

/** Eigen bediening over het beeld: tikken toont of verbergt, na 3 seconden spelen verdwijnt ze vanzelf. */
@Composable
fun VideoControls(player: Player, title: String, onBack: () -> Unit) {
    var shown by rememberSaveable { mutableStateOf(true) }
    var playing by remember { mutableStateOf(player.playWhenReady) }
    var subtitles by remember { mutableStateOf(player.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT && it.isSupported }) }
    var menu by remember { mutableStateOf(false) }
    // Telt aanrakingen, zodat het verbergen opnieuw begint.
    var touches by remember { mutableIntStateOf(0) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(source: Player, events: Player.Events) {
                playing = source.playWhenReady && source.playbackState != Player.STATE_ENDED &&
                    source.playbackState != Player.STATE_IDLE
                subtitles = source.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT && it.isSupported }
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(playing) { if (!playing) shown = true }
    LaunchedEffect(shown, playing, menu, touches) {
        if (shown && playing && !menu) {
            delay(HIDE_AFTER_MS)
            shown = false
        }
    }
    Box(
        Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClickLabel = "Bediening tonen of verbergen",
        ) { shown = !shown },
    )
    AnimatedVisibility(shown, enter = fadeIn(), exit = fadeOut()) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().background(SHADE).safeDrawingPadding()) {
                OpenTopBar(title, Retro.Cream, onBack) {
                    if (subtitles.isNotEmpty()) SubtitleMenu(player, subtitles, menu, { menu = it }, Retro.Cream)
                    CastButton(tint = Retro.Cream, speakers = false)
                }
            }
            CenterButtons(player, playing, Modifier.align(Alignment.Center)) { touches++ }
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(SHADE).safeDrawingPadding()) {
                TimeBar(player) { touches++ }
            }
        }
    }
}

@Composable
private fun CenterButtons(player: Player, playing: Boolean, modifier: Modifier, onTouch: () -> Unit) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = {
                player.seekBack()
                onTouch()
            },
            modifier = Modifier.size(64.dp).background(SHADE, CircleShape),
        ) { Icon(Icons.Rounded.Replay10, "10 seconden terug", Modifier.size(40.dp), Retro.Cream) }
        FilledIconButton(
            onClick = {
                toggle(player)
                onTouch()
            },
            modifier = Modifier.size(96.dp),
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Retro.Orange, contentColor = Retro.Ink),
        ) {
            if (playing) Icon(Icons.Rounded.Pause, "Pauzeren", Modifier.size(56.dp))
            else Icon(Icons.Rounded.PlayArrow, "Afspelen", Modifier.size(56.dp))
        }
        IconButton(
            onClick = {
                player.seekForward()
                onTouch()
            },
            modifier = Modifier.size(64.dp).background(SHADE, CircleShape),
        ) { Icon(Icons.Rounded.Forward10, "10 seconden vooruit", Modifier.size(40.dp), Retro.Cream) }
    }
}

@Composable
private fun TimeBar(player: Player, onTouch: () -> Unit) {
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    var dragged by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0)
            duration = player.duration.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0) ?: 0
            delay(500)
        }
    }
    val end = duration.coerceAtLeast(1).toFloat()
    val shown = if (dragging) dragged else position.toFloat()
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Slider(
            value = shown.coerceIn(0f, end),
            onValueChange = {
                dragging = true
                dragged = it
                onTouch()
            },
            onValueChangeFinished = {
                player.seekTo(dragged.toLong())
                position = dragged.toLong()
                dragging = false
            },
            valueRange = 0f..end,
            colors = SliderDefaults.colors(
                thumbColor = Retro.Orange,
                activeTrackColor = Retro.Orange,
                inactiveTrackColor = Retro.Cream.copy(alpha = 0.3f),
            ),
            modifier = Modifier.semantics { contentDescription = "Plek in de video" },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(shown.toLong()), color = Retro.Cream, style = MaterialTheme.typography.labelMedium)
            Text(formatTime(duration), color = Retro.Cream, style = MaterialTheme.typography.labelMedium)
        }
    }
}
