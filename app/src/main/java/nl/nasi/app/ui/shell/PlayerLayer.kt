package nl.nasi.app.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import nl.nasi.app.ui.common.AppActions
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.music.NowPlayingScreen

private const val SLIDE_MS = 300

/**
 * De grote speler als laag boven de app; dicht bestaat hij niet. [turn] telt hoe vaak hij geopend is,
 * zodat opnieuw openen tijdens het wegschuiven fris begint. [onCovering] meldt of je niets meer eronder ziet.
 */
@Composable
fun PlayerLayer(open: Boolean, turn: Int, onClose: () -> Unit, onCovering: (Boolean) -> Unit) {
    CloseOnBack(open, onClose)
    AnimatedVisibility(
        open,
        enter = slideInVertically(tween(SLIDE_MS)) { it },
        exit = slideOutVertically(tween(SLIDE_MS)) { it },
    ) {
        key(turn) { PlayerContent(onClose, onCovering) }
    }
}

/**
 * Pas na een paar beeldjes aanmelden: de laatst aangemelde wint, en na draaien komt het scherm
 * eronder soms later dan de speler.
 */
@Composable
private fun CloseOnBack(open: Boolean, onClose: () -> Unit) {
    if (!open) return
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        repeat(2) { withFrameNanos { } }
        ready = true
    }
    if (ready) BackHandler(onBack = onClose)
}

@Composable
private fun AnimatedVisibilityScope.PlayerContent(onClose: () -> Unit, onCovering: (Boolean) -> Unit) {
    val actions = LocalActions.current
    val close by rememberUpdatedState(onClose)
    // Terug in de speler sluit de laag en raakt het scherm eronder niet.
    val inside = remember(actions) {
        object : AppActions by actions {
            override fun back() = close()
        }
    }
    var atRest by remember { mutableStateOf(true) }
    val there = transition.currentState == EnterExitState.Visible && transition.targetState == EnterExitState.Visible
    LaunchedEffect(there, atRest) { onCovering(there && atRest) }
    DisposableEffect(Unit) { onDispose { onCovering(false) } }
    // Houdt aanrakingen tegen, zodat er niets onder de speler reageert.
    Box(Modifier.fillMaxSize().pointerInput(Unit) {}) {
        CompositionLocalProvider(LocalActions provides inside) { NowPlayingScreen { atRest = it } }
    }
}
