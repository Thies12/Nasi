package nl.nasi.desktop.system

import com.sun.jna.Library
import com.sun.jna.Native
import java.util.concurrent.Executors

private const val CONTINUOUS = 0x80000000.toInt()
private const val SYSTEM_REQUIRED = 0x1
private const val DISPLAY_REQUIRED = 0x2

/** Houdt de computer en het scherm wakker zolang er een video speelt. */
object KeepAwake {
    private interface Power : Library {
        fun SetThreadExecutionState(flags: Int): Int
    }

    private val power by lazy { runCatching { Native.load("kernel32", Power::class.java) }.getOrNull() }

    // De wens hoort bij de thread die hem uitsprak: altijd dezelfde.
    private val thread = Executors.newSingleThreadExecutor { Thread(it, "nasi-wakker").apply { isDaemon = true } }

    fun set(on: Boolean) {
        thread.execute {
            power?.SetThreadExecutionState(
                if (on) CONTINUOUS or SYSTEM_REQUIRED or DISPLAY_REQUIRED else CONTINUOUS,
            )
        }
    }
}
