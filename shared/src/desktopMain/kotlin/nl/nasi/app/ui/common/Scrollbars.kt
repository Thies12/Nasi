package nl.nasi.app.ui.common

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.v2.ScrollbarAdapter

actual val hasMouse: Boolean = true

@Composable
actual fun WithScrollbar(state: LazyListState, modifier: Modifier, content: @Composable (Modifier) -> Unit) =
    Beside(rememberScrollbarAdapter(state), modifier, content)

@Composable
actual fun WithScrollbar(state: LazyGridState, modifier: Modifier, content: @Composable (Modifier) -> Unit) =
    Beside(rememberScrollbarAdapter(state), modifier, content)

@Composable
private fun Beside(adapter: ScrollbarAdapter, modifier: Modifier, content: @Composable (Modifier) -> Unit) {
    Box(modifier, propagateMinConstraints = true) {
        content(Modifier)
        Box(Modifier.matchParentSize()) {
            VerticalScrollbar(adapter, Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
    }
}
