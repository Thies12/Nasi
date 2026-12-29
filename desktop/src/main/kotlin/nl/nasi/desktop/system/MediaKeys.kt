package nl.nasi.desktop.system

import com.sun.jna.platform.win32.Kernel32
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinUser

private const val PLAY_PAUSE = 0xB3
private const val NEXT = 0xB0
private const val PREVIOUS = 0xB1
private const val STOP = 0xB2

enum class MediaKey { PLAY_PAUSE, NEXT, PREVIOUS, STOP }

private val KEYS = mapOf(
    PLAY_PAUSE to MediaKey.PLAY_PAUSE, NEXT to MediaKey.NEXT, PREVIOUS to MediaKey.PREVIOUS, STOP to MediaKey.STOP,
)

/**
 * De mediatoetsen van het toetsenbord, ook als Nasi niet vooraan staat. Alleen aangemeld zolang er in Nasi iets
 * klaarstaat, zodat andere spelers de toetsen anders gewoon houden.
 */
class MediaKeys(private val pressed: (MediaKey) -> Unit) {
    private var thread: Thread? = null
    @Volatile private var id = 0

    @Synchronized
    fun listen(on: Boolean) {
        if (on == (thread != null)) return
        if (on) {
            thread = Thread(::loop, "nasi-mediatoetsen").apply { isDaemon = true; start() }
        } else {
            val running = thread ?: return
            thread = null
            // Wachten tot de thread zijn wachtrij heeft, anders komt het stopbericht niet aan.
            var tries = 0
            while (id == 0 && tries++ < 100) Thread.sleep(10)
            User32.INSTANCE.PostThreadMessage(id, WinUser.WM_QUIT, null, null)
            running.join(1_000)
            id = 0
        }
    }

    private fun loop() {
        val message = WinUser.MSG()
        // Dit maakt de berichtenwachtrij van deze thread.
        User32.INSTANCE.PeekMessage(message, null, 0, 0, 0)
        KEYS.keys.forEach { User32.INSTANCE.RegisterHotKey(null, it, 0, it) }
        id = Kernel32.INSTANCE.GetCurrentThreadId()
        try {
            while (User32.INSTANCE.GetMessage(message, null, 0, 0) > 0) {
                if (message.message == WinUser.WM_HOTKEY) KEYS[message.wParam.toInt()]?.let(pressed)
            }
        } finally {
            KEYS.keys.forEach { User32.INSTANCE.UnregisterHotKey(null, it) }
        }
    }
}
