package nl.nasi.desktop.mpv

import com.sun.jna.Callback
import com.sun.jna.CallbackReference
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import java.io.File

// Een eigen, kleine koppeling met libmpv: alleen wat Nasi gebruikt (zie client.h, render.h en stream_cb.h).

interface MpvApi : Library {
    fun mpv_create(): Pointer?
    fun mpv_initialize(mpv: Pointer): Int
    fun mpv_terminate_destroy(mpv: Pointer)
    fun mpv_set_option_string(mpv: Pointer, name: String, value: String): Int
    fun mpv_set_property_string(mpv: Pointer, name: String, value: String): Int
    fun mpv_get_property_string(mpv: Pointer, name: String): Pointer?
    fun mpv_free(data: Pointer)
    fun mpv_command(mpv: Pointer, args: Array<String>): Int
    fun mpv_observe_property(mpv: Pointer, userdata: Long, name: String, format: Int): Int
    fun mpv_wait_event(mpv: Pointer, timeout: Double): Pointer
    fun mpv_wakeup(mpv: Pointer)
    fun mpv_request_log_messages(mpv: Pointer, level: String): Int
    fun mpv_stream_cb_add_ro(mpv: Pointer, protocol: String, userData: Pointer?, open: OpenCallback): Int
    fun mpv_render_context_create(result: PointerByReference, mpv: Pointer, params: Pointer): Int
    fun mpv_render_context_set_update_callback(context: Pointer, callback: UpdateCallback?, data: Pointer?)
    fun mpv_render_context_update(context: Pointer): Long
    fun mpv_render_context_render(context: Pointer, params: Pointer): Int
    fun mpv_render_context_free(context: Pointer)
}

fun interface OpenCallback : Callback {
    fun invoke(userData: Pointer?, uri: Pointer, info: Pointer): Int
}

fun interface ReadCallback : Callback {
    fun invoke(cookie: Pointer?, buffer: Pointer, bytes: Long): Long
}

fun interface SeekCallback : Callback {
    fun invoke(cookie: Pointer?, offset: Long): Long
}

fun interface SizeCallback : Callback {
    fun invoke(cookie: Pointer?): Long
}

fun interface CookieCallback : Callback {
    fun invoke(cookie: Pointer?)
}

fun interface UpdateCallback : Callback {
    fun invoke(data: Pointer?)
}

internal fun pointerOf(callback: Callback): Pointer = CallbackReference.getFunctionPointer(callback)

object Format {
    const val STRING = 1
    const val FLAG = 3
    const val INT64 = 4
    const val DOUBLE = 5
}

object EventId {
    const val NONE = 0
    const val SHUTDOWN = 1
    const val LOG_MESSAGE = 2
    const val START_FILE = 6
    const val END_FILE = 7
    const val FILE_LOADED = 8
    const val PROPERTY_CHANGE = 22
}

const val END_REASON_ERROR = 4
const val ERROR_LOADING_FAILED = -13
const val ERROR_GENERIC = -20

/** Waar libmpv staat, en of hij er is. Zonder libmpv opent Nasi muziek en video in een ander programma. */
object Mpv {
    private val folder: String? =
        System.getProperty("nasi.mpv.dir") ?: System.getProperty("compose.application.resources.dir")

    private val file: File? = folder?.let { File(it, "libmpv-2.dll") }?.takeIf { it.isFile }

    val api: MpvApi? by lazy {
        val dll = file ?: return@lazy null
        runCatching {
            Native.load(dll.absolutePath, MpvApi::class.java, mapOf(Library.OPTION_STRING_ENCODING to "UTF-8"))
        }.getOrNull()
    }

    val available: Boolean get() = api != null
}
