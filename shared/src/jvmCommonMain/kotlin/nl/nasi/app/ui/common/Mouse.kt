package nl.nasi.app.ui.common

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput

/** Waar op een computer met muis en toetsenbord. Op de telefoon doet alles hieronder niets. */
expect val hasMouse: Boolean

/** Rechts klikken doet hetzelfde als lang indrukken. */
fun Modifier.rightClick(action: (() -> Unit)?): Modifier {
    if (!hasMouse || action == null) return this
    return pointerInput(action) {
        awaitEachGesture {
            // Vóór de gewone klik, zodat die er niet ook op reageert.
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                event.changes.forEach { it.consume() }
                action()
            }
        }
    }
}

/** Het muiswiel: [turned] krijgt de richting (omlaag is positief) en de plek van de aanwijzer. */
fun Modifier.mouseWheel(key: Any?, turned: (delta: Float, at: Offset, width: Int, height: Int) -> Unit): Modifier {
    if (!hasMouse) return this
    return pointerInput(key) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type != PointerEventType.Scroll) continue
                val change = event.changes.first()
                val delta = change.scrollDelta.y.takeIf { it != 0f } ?: change.scrollDelta.x
                change.consume()
                if (delta != 0f) turned(delta, change.position, size.width, size.height)
            }
        }
    }
}

/** Een lijst met een schuifbalk ernaast, op een computer. [modifier] gaat naar de buitenkant. */
@Composable
expect fun WithScrollbar(state: LazyListState, modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit)

@Composable
expect fun WithScrollbar(state: LazyGridState, modifier: Modifier = Modifier, content: @Composable (Modifier) -> Unit)
