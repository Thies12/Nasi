package nl.nasi.app.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import nl.nasi.app.ui.theme.Retro

/** Bladeren met de muis of de pijltjestoetsen. */
@Composable
internal fun BoxScope.ViewerArrows(pager: PagerState) {
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    fun step(by: Int) {
        val target = (pager.targetPage + by).coerceIn(0, pager.pageCount - 1)
        scope.launch { pager.animateScrollToPage(target) }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(
        Modifier.fillMaxSize().focusRequester(focus).focusable().onKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
            when (it.key) {
                Key.DirectionLeft -> step(-1)
                Key.DirectionRight -> step(1)
                else -> return@onKeyEvent false
            }
            true
        },
    )
    val round = Modifier.padding(12.dp).background(Retro.Ink.copy(alpha = 0.6f), CircleShape)
    if (pager.currentPage > 0) {
        IconButton(onClick = { step(-1) }, Modifier.align(Alignment.CenterStart).then(round)) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Vorige foto", tint = Retro.Cream)
        }
    }
    if (pager.currentPage < pager.pageCount - 1) {
        IconButton(onClick = { step(1) }, Modifier.align(Alignment.CenterEnd).then(round)) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Volgende foto", tint = Retro.Cream)
        }
    }
}
