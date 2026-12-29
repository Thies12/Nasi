package nl.nasi.app.ui.common

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Zoveel schuift een tik van het wiel. */
private val NOTCH = 96.dp

/** Deel van de rij dat een pijltje opschuift. */
private const val PAGE = 0.8f

/** Op een computer schuift het gewone muiswiel de rij onder de aanwijzer opzij; aan het eind schuift de bladzijde weer. */
@Composable
fun Modifier.wheelRow(state: ScrollableState): Modifier {
    if (!hasMouse) return this
    val scope = rememberCoroutineScope()
    return pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (event.type != PointerEventType.Scroll) continue
                val change = event.changes.first()
                val delta = change.scrollDelta.y
                val can = if (delta > 0) state.canScrollForward else state.canScrollBackward
                if (delta == 0f || change.isConsumed || !can) continue
                change.consume()
                scope.launch { state.animateScrollBy(delta * NOTCH.toPx()) }
            }
        }
    }
}

/** Een zijwaartse rij met, op een computer, het wiel en pijltjes aan de randen. */
@Composable
fun RowArrows(state: ScrollableState, content: @Composable () -> Unit) {
    if (!hasMouse) return content()
    var width = 0
    Box(Modifier.fillMaxWidth().wheelRow(state).onSizeChanged { width = it.width }) {
        content()
        if (state.canScrollBackward) Arrow(state, -1, { width }, Alignment.CenterStart)
        if (state.canScrollForward) Arrow(state, 1, { width }, Alignment.CenterEnd)
    }
}

@Composable
private fun BoxScope.Arrow(state: ScrollableState, direction: Int, width: () -> Int, place: Alignment) {
    val scope = rememberCoroutineScope()
    FilledIconButton(
        onClick = { scope.launch { state.animateScrollBy(direction * width() * PAGE) } },
        modifier = Modifier.align(place).padding(horizontal = 4.dp).size(36.dp),
        shape = CircleShape,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        if (direction < 0) Icon(Icons.Rounded.ChevronLeft, "Naar links")
        else Icon(Icons.Rounded.ChevronRight, "Naar rechts")
    }
}
