package nl.nasi.desktop

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import coil3.SingletonImageLoader
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.debounce
import nl.nasi.app.data.settings.Prefs
import nl.nasi.app.res.Res
import nl.nasi.app.res.ic_nasi
import nl.nasi.app.ui.common.DesktopBack
import nl.nasi.desktop.system.BorderlessWindow
import nl.nasi.desktop.system.DesktopKeys
import nl.nasi.desktop.system.Fullscreen
import nl.nasi.desktop.system.LocalFullscreen
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.skiko.SystemTheme
import org.jetbrains.skiko.currentSystemTheme
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.Rectangle

private const val MIN_WIDTH = 420
private const val MIN_HEIGHT = 600

fun main() {
    val container = DesktopContainer()
    SingletonImageLoader.setSafe { container.images.loader }
    val search = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    application {
        val state = remember { savedWindow(container.windowPrefs) }
        val quit = {
            container.close()
            exitApplication()
        }
        container.quit = quit
        var fullScreen by remember { mutableStateOf(false) }
        KeepWindow(state, container.windowPrefs) { fullScreen }
        Window(
            onCloseRequest = quit,
            state = state,
            title = "Nasi",
            icon = painterResource(Res.drawable.ic_nasi),
            onPreviewKeyEvent = { it.type == KeyEventType.KeyDown && DesktopKeys.handle(it.key) },
            onKeyEvent = { keyPressed(it, search) },
        ) {
            val fullscreen = remember {
                val borderless = BorderlessWindow { window.windowHandle }
                Fullscreen({ fullScreen }) { on ->
                    fullScreen = on
                    borderless.set(on)
                }
            }
            LaunchedEffect(Unit) { window.minimumSize = Dimension(MIN_WIDTH, MIN_HEIGHT) }
            // Windows vertelt een wissel niet uit zichzelf.
            val windowsDark by produceState(currentSystemTheme == SystemTheme.DARK) {
                while (true) {
                    delay(2_000)
                    value = currentSystemTheme == SystemTheme.DARK
                }
            }
            CompositionLocalProvider(LocalFullscreen provides fullscreen) {
                NasiContent(container, windowsDark, search) { dark ->
                    DisposableEffect(dark) {
                        darkTitleBar(window, dark)
                        onDispose {}
                    }
                }
            }
        }
    }
}

/** Esc en Alt+pijl links gaan terug, Ctrl+F zoekt. Alleen wat het scherm zelf niet gebruikte komt hier. */
private fun keyPressed(event: KeyEvent, search: MutableSharedFlow<Unit>): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when {
        event.isCtrlPressed && event.key == Key.F -> search.tryEmit(Unit)
        event.key == Key.Escape || (event.isAltPressed && event.key == Key.DirectionLeft) -> DesktopBack.handle()
        else -> false
    }
}

/** De vorige maat en plek, als die nog op een scherm past. */
private fun savedWindow(prefs: Prefs): WindowState {
    val width = prefs.getInt("width", 1200).coerceAtLeast(MIN_WIDTH)
    val height = prefs.getInt("height", 800).coerceAtLeast(MIN_HEIGHT)
    val x = prefs.getInt("x", Int.MIN_VALUE)
    val y = prefs.getInt("y", Int.MIN_VALUE)
    val visible = x != Int.MIN_VALUE && GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any {
        it.defaultConfiguration.bounds.intersects(Rectangle(x + 40, y, width - 80, 40))
    }
    return WindowState(
        placement = if (prefs.getBoolean("maximized", false)) WindowPlacement.Maximized else WindowPlacement.Floating,
        position = if (visible) WindowPosition(x.dp, y.dp) else WindowPosition.PlatformDefault,
        size = DpSize(width.dp, height.dp),
    )
}

@OptIn(FlowPreview::class)
@androidx.compose.runtime.Composable
private fun KeepWindow(state: WindowState, prefs: Prefs, isFullScreen: () -> Boolean) {
    LaunchedEffect(state) {
        snapshotFlow { Triple(state.size, state.position, state.placement) }.debounce(500).collect { (size, position, placement) ->
            // Volledig scherm is iets van even; dat wordt niet onthouden.
            if (isFullScreen()) return@collect
            prefs.edit {
                putBoolean("maximized", placement == WindowPlacement.Maximized)
                // Bij groot blijft de gewone maat bewaard.
                if (placement == WindowPlacement.Floating) {
                    putInt("width", size.width.value.toInt())
                    putInt("height", size.height.value.toInt())
                    if (position is WindowPosition.Absolute) {
                        putInt("x", position.x.value.toInt())
                        putInt("y", position.y.value.toInt())
                    }
                }
            }
        }
    }
}
