package nl.nasi.app.ui.browse

import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val HANDLE = 56.dp

/** Greep aan de rechterkant om snel door een lange lijst te gaan, met een ballon met letter of maand. */
@Composable
fun FastScroller(state: LazyListState, label: (Int) -> String, modifier: Modifier = Modifier) {
    val total by remember(state) { derivedStateOf { state.layoutInfo.totalItemsCount } }
    if (total < 16) return
    val scope = rememberCoroutineScope()
    var dragged by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val count by rememberUpdatedState(total)
    val place by remember(state) {
        derivedStateOf {
            val visible = state.layoutInfo.visibleItemsInfo.size
            state.firstVisibleItemIndex / (state.layoutInfo.totalItemsCount - visible).coerceAtLeast(1).toFloat()
        }
    }
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val track = maxHeight - HANDLE
        // Pas bij het plaatsen gelezen: schuiven tekent niets opnieuw op.
        val at = { (if (dragging) dragged else place).coerceIn(0f, 1f) }
        Box(
            Modifier.align(Alignment.TopEnd).offset { IntOffset(0, (track * at()).roundToPx()) }.width(48.dp).height(HANDLE)
                .semantics { contentDescription = "Snel schuiven" }
                .pointerInput(state) {
                    fun go() {
                        scope.launch { state.scrollToItem((dragged * (count - 1)).toInt()) }
                    }
                    detectVerticalDragGestures(
                        onDragStart = {
                            dragged = place.coerceIn(0f, 1f)
                            dragging = true
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    ) { change, amount ->
                        change.consume()
                        dragged = (dragged + amount / track.toPx()).coerceIn(0f, 1f)
                        go()
                    }
                },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                Modifier.padding(end = 4.dp).width(6.dp).fillMaxSize().clip(RoundedCornerShape(3.dp))
                    .background(if (dragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
            )
        }
        val text = if (dragging) label((dragged * (total - 1)).toInt()) else ""
        if (text.isNotEmpty()) {
            Text(
                text,
                Modifier.align(Alignment.TopEnd).offset { IntOffset(0, (track * at()).roundToPx()) }.padding(end = 40.dp)
                    .clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}
