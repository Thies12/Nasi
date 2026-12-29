package nl.nasi.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties

/** Alles wat op "terug" wil reageren; de laatst aangemelde wint, net als op Android. */
object DesktopBack {
    private val handlers = mutableListOf<() -> Unit>()

    internal fun add(handler: () -> Unit): () -> Unit {
        handlers.add(handler)
        return { handlers.remove(handler) }
    }

    /** Waar als een scherm de toets zelf gebruikt heeft. */
    fun handle(): Boolean = handlers.lastOrNull()?.also { it() } != null
}

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val current by rememberUpdatedState(onBack)
    val handler = remember { { current() } }
    DisposableEffect(enabled) {
        val remove = if (enabled) DesktopBack.add(handler) else null
        onDispose { remove?.invoke() }
    }
}

@Composable
actual fun SystemBars(hidden: Boolean) = Unit

@Composable
actual fun motionAllowed(): Boolean = true

actual fun Modifier.ownGestures(): Modifier = this

actual val canBlur: Boolean = true

actual fun fullScreenDialog() = DialogProperties(usePlatformDefaultWidth = false)
