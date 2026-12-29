package nl.nasi.app.ui.rack

import nl.nasi.app.ui.common.mouseWheel
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import nl.nasi.app.ui.open.motionOn

/** Zoveel van de breedte of hoogte vegen is één doosje verder. */
private const val SIDE_STEP = 0.096f
private const val UP_STEP = 0.046f

/**
 * Bladeren door de bak: naar links vegen is volgende, naar rechts vorige; omlaag slepen is ook volgende.
 * De richting waarin het vegen begint telt.
 */
@Composable
internal fun Modifier.rackSwipe(position: Animatable<Float, AnimationVector1D>, count: Int): Modifier {
    val scope = rememberCoroutineScope()
    val animate = motionOn()
    val wheel = mouseWheel(position) { delta, _, _, _ ->
        val target = (position.targetValue.roundToInt() + if (delta > 0) 1 else -1).coerceIn(places(count))
        scope.launch { position.slideTo(target, animate, 0f) }
    }
    return wheel.pointerInput(position, count, animate) {
        val range = places(count)
        val tracker = VelocityTracker()
        var sideways: Boolean? = null
        // Zelf bijhouden: [position] loopt bij snel vegen achter op de vinger.
        var place = position.value
        fun along(x: Float, y: Float) = if (sideways == true) x else y
        fun step() = if (sideways == true) -size.width * SIDE_STEP else size.height * UP_STEP
        fun release() {
            if (sideways == null) return
            val speed = tracker.calculateVelocity()
            val velocity = along(speed.x, speed.y) / step()
            val target = exponentialDecay<Float>(frictionMultiplier = 1.5f)
                .calculateTargetValue(place, velocity)
                .roundToInt()
                .coerceIn(range)
            scope.launch { position.slideTo(target, animate, velocity) }
        }
        detectDragGestures(
            onDragStart = {
                sideways = null
                place = position.value
                tracker.resetTracking()
                scope.launch { position.stop() }
            },
            onDragEnd = ::release,
            onDragCancel = ::release,
        ) { change, amount: Offset ->
            change.consume()
            if (sideways == null) sideways = abs(amount.x) >= abs(amount.y)
            tracker.addPosition(change.uptimeMillis, change.position)
            place = (place + along(amount.x, amount.y) / step()).coerceIn(range.first.toFloat(), range.last.toFloat())
            val now = place
            scope.launch { position.snapTo(now) }
        }
    }
}
