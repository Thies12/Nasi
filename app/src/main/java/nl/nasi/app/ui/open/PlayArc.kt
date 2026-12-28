package nl.nasi.app.ui.open

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val GROW_MS = 450

/** De bolle boog die bij afspelen van onderen opkomt. */
@Stable
class PlayArcState(private val scope: CoroutineScope, private val animate: Boolean) {
    val progress = Animatable(0f)
    private var busy = false

    /** Laat de boog groeien en doet daarna [then]. */
    fun grow(then: () -> Unit) {
        if (!animate) return then()
        if (busy) return
        busy = true
        scope.launch {
            progress.animateTo(1f, tween(GROW_MS, easing = FastOutSlowInEasing))
            then()
            // Blijft dit scherm staan (bijvoorbeeld op de tv), dan de boog weer weg.
            delay(GROW_MS.toLong())
            progress.snapTo(0f)
            busy = false
        }
    }
}

@Composable
fun rememberPlayArc(): PlayArcState {
    val scope = rememberCoroutineScope()
    val animate = motionOn()
    return remember(scope, animate) { PlayArcState(scope, animate) }
}

@Composable
fun PlayArc(state: PlayArcState, color: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val p = state.progress.value
        if (p <= 0f) return@Canvas
        val bulge = size.height * 0.14f
        val edge = size.height + bulge - p * (size.height + bulge * 2)
        val path = Path().apply {
            moveTo(0f, edge + bulge)
            quadraticTo(size.width / 2, edge - bulge, size.width, edge + bulge)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(path, color)
    }
}
