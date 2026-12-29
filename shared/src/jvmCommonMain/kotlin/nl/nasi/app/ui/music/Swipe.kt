package nl.nasi.app.ui.music

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Zo snel (per seconde) telt als een zwiep. */
val FLING = 800.dp

/** Een veeg in één richting; maten in pixels. */
interface Swipe {
    fun move(delta: Float)
    fun release(velocity: Float)
}

/** De eerste beweging kiest de richting; daarna doet de andere niet meer mee. */
fun Modifier.lockedSwipe(horizontal: Swipe?, vertical: Swipe?): Modifier = pointerInput(horizontal, vertical) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var first = Offset.Zero
        val start = awaitTouchSlopOrCancellation(down.id) { change, over ->
            change.consume()
            first = over
        } ?: return@awaitEachGesture
        val sideways = abs(first.x) > abs(first.y)
        val swipe = (if (sideways) horizontal else vertical) ?: return@awaitEachGesture
        val tracker = VelocityTracker()
        var total = 0f
        fun follow(change: PointerInputChange, amount: Offset) {
            val step = if (sideways) amount.x else amount.y
            total += step
            tracker.addPosition(change.uptimeMillis, Offset(total, 0f))
            swipe.move(step)
        }
        follow(start, first)
        drag(start.id) {
            follow(it, it.positionChange())
            it.consume()
        }
        swipe.release(tracker.calculateVelocity().x)
    }
}

/** Omlaag vegen: de speler beweegt mee en sluit voorbij een kwart van de hoogte of met een zwiep. */
class Dismiss(private val scope: CoroutineScope, private val fling: Float, private val close: () -> Unit) : Swipe {
    var offset by mutableFloatStateOf(0f)
        private set
    var height = 1
    private var closed = false

    override fun move(delta: Float) {
        if (!closed) offset = (offset + delta).coerceAtLeast(0f)
    }

    override fun release(velocity: Float) {
        if (closed) return
        if (offset > height * 0.25f || (velocity > fling && offset > 0f)) {
            closed = true
            close()
        } else {
            scope.launch { animate(offset, 0f) { value, _ -> offset = value } }
        }
    }
}

@Composable
fun rememberDismiss(onClose: () -> Unit): Dismiss {
    val scope = rememberCoroutineScope()
    val fling = with(LocalDensity.current) { FLING.toPx() }
    val close by rememberUpdatedState(onClose)
    return remember { Dismiss(scope, fling) { close() } }
}

/** Omhoog vegen, voor de minibalk. */
@Composable
fun rememberSwipeUp(onUp: () -> Unit): Swipe {
    val open by rememberUpdatedState(onUp)
    val enough = with(LocalDensity.current) { 32.dp.toPx() }
    return remember {
        object : Swipe {
            private var moved = 0f
            override fun move(delta: Float) {
                moved += delta
            }
            override fun release(velocity: Float) {
                if (moved < -enough) open()
                moved = 0f
            }
        }
    }
}
