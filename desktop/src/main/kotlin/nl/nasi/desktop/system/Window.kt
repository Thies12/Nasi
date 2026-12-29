package nl.nasi.desktop.system

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.key.Key
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser

/** Toetsen voor het scherm dat bovenop ligt, voor knoppen en schuifbalken ze zelf pakken. */
object DesktopKeys {
    private val handlers = mutableListOf<(Key) -> Boolean>()

    fun add(handler: (Key) -> Boolean): () -> Unit {
        handlers.add(handler)
        return { handlers.remove(handler) }
    }

    fun handle(key: Key): Boolean = handlers.lastOrNull()?.invoke(key) ?: false
}

/** Volledig scherm; het venster vult dit in. */
class Fullscreen(private val isOn: () -> Boolean, private val set: (Boolean) -> Unit) {
    private var ours = false
    val on: Boolean get() = isOn()

    fun toggle() {
        ours = !on
        set(!on)
    }

    fun leave() {
        ours = false
        set(false)
    }

    /** Bij het weggaan van een scherm: alleen wat dat scherm zelf aanzette. */
    fun leaveIfOurs() {
        if (ours) leave()
    }
}

val LocalFullscreen = staticCompositionLocalOf { Fullscreen({ false }, {}) }

private const val SWP_FRAMECHANGED = 0x0020
private const val SWP_NOZORDER = 0x0004
private const val SWP_ASYNC = 0x4000

/**
 * Volledig scherm als een randloos venster over het hele beeldscherm. Niet het "exclusieve" volledige
 * scherm van Java: dat klapt weg zodra je op een ander scherm of programma klikt.
 */
class BorderlessWindow(private val handle: () -> Long) {
    private var before: Pair<Int, WinDef.RECT>? = null

    fun set(on: Boolean) {
        val user = User32.INSTANCE
        val window = WinDef.HWND(Pointer(handle()))
        if (on && before == null) {
            val style = user.GetWindowLong(window, WinUser.GWL_STYLE)
            val place = WinDef.RECT().also { user.GetWindowRect(window, it) }
            val monitor = WinUser.MONITORINFO()
            val found = user.GetMonitorInfo(user.MonitorFromWindow(window, WinUser.MONITOR_DEFAULTTONEAREST), monitor)
            if (!found.booleanValue()) return
            before = style to place
            user.SetWindowLong(window, WinUser.GWL_STYLE, style and WinUser.WS_OVERLAPPEDWINDOW.inv())
            move(window, monitor.rcMonitor)
        } else if (!on) {
            val (style, place) = before ?: return
            before = null
            user.SetWindowLong(window, WinUser.GWL_STYLE, style)
            move(window, place)
        }
    }

    private fun move(window: WinDef.HWND, to: WinDef.RECT) {
        User32.INSTANCE.SetWindowPos(
            window, null, to.left, to.top, to.right - to.left, to.bottom - to.top,
            SWP_FRAMECHANGED or SWP_NOZORDER or SWP_ASYNC,
        )
    }
}
