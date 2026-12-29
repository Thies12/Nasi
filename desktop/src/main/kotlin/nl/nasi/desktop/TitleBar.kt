package nl.nasi.desktop

import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import java.awt.Window

private const val DARK_TITLE_BAR = 20

/** Een donkere titelbalk als Nasi donker is. Lukt dat niet (oudere Windows), dan blijft hij gewoon. */
fun darkTitleBar(window: Window, dark: Boolean) {
    runCatching {
        val handle = Pointer(Native.getWindowID(window))
        NativeLibrary.getInstance("dwmapi").getFunction("DwmSetWindowAttribute")
            .invokeInt(arrayOf(handle, DARK_TITLE_BAR, IntByReference(if (dark) 1 else 0), 4))
    }
}
