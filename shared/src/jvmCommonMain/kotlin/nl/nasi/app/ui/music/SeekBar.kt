package nl.nasi.app.ui.music

import nl.nasi.app.ui.common.LocalContainer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import nl.nasi.app.ui.common.formatTime
import nl.nasi.app.ui.open.motionOn
import nl.nasi.app.ui.theme.Tint

/** Loopt altijd vooruit, ook als de klok verzet wordt. */
private fun uptimeMillis(): Long = System.nanoTime() / 1_000_000

private const val POLL_MS = 500L
private const val HOLD_MS = 1_500L
private const val HOLD_TV_MS = 4_000L

private fun placeLabel(tv: TvInfo?): String = when {
    tv == null -> "Plek in het nummer"
    tv.speaker -> "Plek op de speaker"
    else -> "Plek op de tv"
}

/** De tijdbalk met de tijden eronder. De plek wordt alleen bij het tekenen gelezen. */
@Composable
fun SeekBar(source: PlayerSource, tint: Tint) {
    val latest by rememberUpdatedState(source)
    val clock = remember(source.cover?.path) { SeekClock(if (source.tv != null) HOLD_TV_MS else HOLD_MS) }
    val position = remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var dragged by remember { mutableStateOf<Long?>(null) }
    val motion = motionOn()
    val owner = LocalLifecycleOwner.current
    val tags = LocalContainer.current.tags.tags
    LaunchedEffect(clock, source.isPlaying, motion, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var polled = 0L
            while (true) {
                val now = uptimeMillis()
                if (now - polled >= POLL_MS) {
                    val length = knownDuration(latest.duration, latest.cover, tags.value)
                    clock.poll(latest.position, length, latest.isPlaying, now)
                    duration = clock.duration
                    polled = now
                }
                position.longValue = clock.positionAt(now)
                if (latest.isPlaying && motion) withFrameNanos { } else delay(POLL_MS)
            }
        }
    }
    val shown = { dragged ?: position.longValue }
    val seek = { to: Long ->
        clock.seek(to, uptimeMillis())
        position.longValue = to
        latest.seekTo(to)
    }
    Column(Modifier.fillMaxWidth()) {
        Track(shown, duration, tint, placeLabel(source.tv), { dragged = it }, seek)
        Times(shown, duration, tint)
    }
}

@Composable
private fun Times(shown: () -> Long, duration: Long, tint: Tint) {
    val latest by rememberUpdatedState(shown)
    // Alleen opnieuw opbouwen als de seconde verandert.
    val second by remember { derivedStateOf { latest() / 1000 } }
    val style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatTime(second * 1000), color = tint.on, style = style)
        Text(endLabel(duration), color = tint.on, style = style)
    }
}

/** Dunne balk met een bolletje dat groeit als je het vastpakt. [onDrag] krijgt null bij loslaten. */
@Composable
private fun Track(
    shown: () -> Long,
    duration: Long,
    tint: Tint,
    label: String,
    onDrag: (Long?) -> Unit,
    onSeek: (Long) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val thumb = animateDpAsState(if (pressed) 11.dp else 7.dp, label = "bolletje")
    val end by rememberUpdatedState(duration.coerceAtLeast(1))
    val seek by rememberUpdatedState(onSeek)
    val moved by rememberUpdatedState(onDrag)
    val latest by rememberUpdatedState(shown)
    // Zonder duur valt er niet te spoelen.
    val known by rememberUpdatedState(duration > 0)
    val second by remember { derivedStateOf { latest() / 1000 } }
    // Hier gelezen, zodat schermlezers de nieuwe plek horen.
    val now = second * 1000f
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun at(x: Float): Long = ((x / size.width).coerceIn(0f, 1f) * end).toLong()
                    val down = awaitFirstDown()
                    down.consume()
                    if (!known) return@awaitEachGesture
                    var chosen = at(down.position.x)
                    pressed = true
                    moved(chosen)
                    val lifted = drag(down.id) {
                        chosen = at(it.position.x)
                        moved(chosen)
                        it.consume()
                    }
                    if (lifted) seek(chosen)
                    moved(null)
                    pressed = false
                }
            }
            .semantics {
                contentDescription = label
                val last = end.toFloat()
                progressBarRangeInfo = ProgressBarRangeInfo(now.coerceIn(0f, last), 0f..last)
                setProgress {
                    if (known) seek(it.toLong().coerceIn(0L, end))
                    known
                }
            },
    ) {
        val fraction = progressOf(shown(), duration)
        val high = 6.dp.toPx()
        val top = Offset(0f, (size.height - high) / 2)
        val round = CornerRadius(high / 2)
        drawRoundRect(tint.on.copy(alpha = 0.25f), top, Size(size.width, high), round)
        drawRoundRect(tint.on, top, Size(size.width * fraction, high), round)
        drawCircle(tint.on, thumb.value.toPx(), Offset(size.width * fraction, center.y))
    }
}
