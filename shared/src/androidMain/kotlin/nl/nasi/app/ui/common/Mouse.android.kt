package nl.nasi.app.ui.common

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

actual val hasMouse: Boolean = false

@Composable
actual fun WithScrollbar(state: LazyListState, modifier: Modifier, content: @Composable (Modifier) -> Unit) =
    content(modifier)

@Composable
actual fun WithScrollbar(state: LazyGridState, modifier: Modifier, content: @Composable (Modifier) -> Unit) =
    content(modifier)
