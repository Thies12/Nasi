package nl.nasi.desktop.mpv

import com.sun.jna.Memory
import com.sun.jna.Pointer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Niets van de computer of het net mag meedoen: geen eigen instellingen, geen scripts, geen adressen of bestanden
 * waar een mediabestand naar verwijst. Alleen wat Nasi zelf opent (nasi://) speelt.
 */
private val SAFE = listOf(
    "config" to "no", "load-scripts" to "no", "ytdl" to "no", "load-auto-profiles" to "no",
    "load-stats-overlay" to "no", "load-console" to "no", "load-commands" to "no", "load-select" to "no",
    "load-positioning" to "no", "load-context-menu" to "no", "osc" to "no", "terminal" to "no",
    "input-default-bindings" to "no", "input-builtin-bindings" to "no", "input-vo-keyboard" to "no",
    "input-media-keys" to "no", "access-references" to "no", "ordered-chapters" to "no", "sub-auto" to "no",
    "audio-file-auto" to "no", "cover-art-auto" to "no", "resume-playback" to "no",
    "save-position-on-quit" to "no", "cache-on-disk" to "no", "idle" to "yes",
)

sealed interface MpvEvent {
    data object Started : MpvEvent
    data object Loaded : MpvEvent
    data class Ended(val failed: Boolean) : MpvEvent
    /** [value] is null als mpv de waarde nu niet weet. */
    data class Changed(val name: String, val value: Any?) : MpvEvent
    data class Log(val prefix: String, val level: String, val text: String) : MpvEvent
}

/**
 * Een mpv. [events] komt op een eigen thread binnen. Na [close] doen alle functies niets meer.
 */
class MpvHandle(
    options: Map<String, String>,
    logLevel: String? = null,
    private val events: (MpvEvent) -> Unit,
) : AutoCloseable {
    private val api = checkNotNull(Mpv.api) { "libmpv ontbreekt" }
    val pointer: Pointer = checkNotNull(api.mpv_create()) { "mpv starten lukte niet" }
    private val closed = AtomicBoolean()
    private val lock = ReentrantReadWriteLock()

    /** Terugroepfuncties die mpv nog kent; zonder verwijzing zou Java ze opruimen. */
    val keep = mutableListOf<Any>()
    private val thread: Thread

    init {
        (SAFE + options.toList()).forEach { (name, value) -> api.mpv_set_option_string(pointer, name, value) }
        logLevel?.let { api.mpv_request_log_messages(pointer, it) }
        check(api.mpv_initialize(pointer) >= 0) { "mpv starten lukte niet" }
        thread = Thread({ listen() }, "nasi-mpv").apply { isDaemon = true; start() }
    }

    /** Doet [action] alleen zolang mpv er nog is. */
    private fun <T> alive(otherwise: T, action: () -> T): T = lock.read { if (closed.get()) otherwise else action() }

    fun command(vararg args: String): Boolean = alive(false) { api.mpv_command(pointer, arrayOf(*args)) >= 0 }

    fun set(name: String, value: String): Boolean =
        alive(false) { api.mpv_set_property_string(pointer, name, value) >= 0 }

    fun set(name: String, value: Boolean) = set(name, if (value) "yes" else "no")

    fun get(name: String): String? = alive(null) {
        val text = api.mpv_get_property_string(pointer, name) ?: return@alive null
        try {
            text.getString(0, "UTF-8")
        } finally {
            api.mpv_free(text)
        }
    }

    fun observe(name: String, format: Int) = alive(Unit) { api.mpv_observe_property(pointer, 0, name, format); Unit }

    private fun listen() {
        while (!closed.get()) {
            val event = api.mpv_wait_event(pointer, 1.0)
            val id = event.getInt(0)
            if (id == EventId.SHUTDOWN) break
            if (id == EventId.NONE || closed.get()) continue
            runCatching { read(id, event.getPointer(16))?.let(events) }.onFailure { it.printStackTrace() }
        }
    }

    private fun read(id: Int, data: Pointer?): MpvEvent? = when (id) {
        EventId.START_FILE -> MpvEvent.Started
        EventId.FILE_LOADED -> MpvEvent.Loaded
        EventId.END_FILE -> data?.let { MpvEvent.Ended(it.getInt(0) == END_REASON_ERROR) }
        EventId.PROPERTY_CHANGE -> data?.let(::changed)
        EventId.LOG_MESSAGE -> data?.let {
            MpvEvent.Log(text(it, 0), text(it, 8), text(it, 16).trimEnd())
        }
        else -> null
    }

    private fun text(data: Pointer, offset: Long): String = data.getPointer(offset).getString(0, "UTF-8")

    private fun changed(data: Pointer): MpvEvent.Changed {
        val name = text(data, 0)
        val format = data.getInt(8)
        val value = data.getPointer(16)
        return MpvEvent.Changed(
            name,
            when {
                value == null -> null
                format == Format.FLAG -> value.getInt(0) != 0
                format == Format.INT64 -> value.getLong(0)
                format == Format.DOUBLE -> value.getDouble(0)
                format == Format.STRING -> value.getPointer(0).getString(0, "UTF-8")
                else -> null
            },
        )
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        // Wachten tot lopende opdrachten klaar zijn.
        lock.write {}
        api.mpv_wakeup(pointer)
        if (Thread.currentThread() !== thread) thread.join(3_000)
        api.mpv_terminate_destroy(pointer)
        keep.clear()
    }
}

/** Een blok geheugen met een nul-afgesloten tekst, voor parameters. */
internal fun nativeText(text: String): Memory {
    val bytes = text.toByteArray()
    return Memory(bytes.size + 1L).apply {
        write(0, bytes, 0, bytes.size)
        setByte(bytes.size.toLong(), 0)
    }
}
