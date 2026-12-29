package nl.nasi.desktop.mpv

import com.sun.jna.CallbackThreadInitializer
import com.sun.jna.Native
import com.sun.jna.Pointer
import nl.nasi.app.data.nas.BlockReader
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasFile
import nl.nasi.app.data.nas.NasPath
import java.util.Collections

private const val MOST_AT_ONCE = 512 * 1024

/**
 * Laat mpv `nasi://`-adressen rechtstreeks van de NAS lezen: geen tijdelijke bestanden, geen server, en mpv krijgt
 * geen inloggegevens. [failed] meldt dat lezen onderweg mislukte.
 */
class NasStreams(private val client: () -> NasClient?, private val failed: (NasException) -> Unit = {}) {

    private inner class Stream(private val file: NasFile) {
        private val reader = BlockReader(file)
        private val buffer = ByteArray(MOST_AT_ONCE)
        private var position = 0L
        @Volatile private var cancelled = false

        val read = ReadCallback { _, target, bytes ->
            if (cancelled) return@ReadCallback -1L
            try {
                val count = reader.read(position, buffer, 0, minOf(bytes, MOST_AT_ONCE.toLong()).toInt())
                if (count <= 0) return@ReadCallback 0L
                target.write(0, buffer, 0, count)
                position += count
                count.toLong()
            } catch (error: Exception) {
                if (!cancelled) failed(error as? NasException ?: NasException(NasException.Reason.INTERRUPTED))
                -1L
            }
        }
        val seek = SeekCallback { _, offset ->
            if (offset < 0 || offset > file.size) ERROR_GENERIC.toLong() else offset.also { position = it }
        }
        val size = SizeCallback { file.size }
        val cancel = CookieCallback { cancelled = true }
        val close = CookieCallback {
            runCatching { file.close() }
            open.remove(this)
        }
    }

    private val open: MutableSet<Stream> = Collections.synchronizedSet(HashSet())

    private val opener = OpenCallback { _, uri, info ->
        try {
            val nas = client() ?: return@OpenCallback ERROR_LOADING_FAILED
            val stream = Stream(nas.openRead(NasPath.parse(uri.getString(0, "UTF-8"))))
            open.add(stream)
            listOf(stream.read, stream.seek, stream.size, stream.close, stream.cancel)
                .forEachIndexed { index, callback -> info.setPointer(8L * (index + 1), pointerOf(callback)) }
            0
        } catch (error: Exception) {
            (error as? NasException)?.let(failed)
            ERROR_LOADING_FAILED
        }
    }

    fun register(mpv: MpvHandle) {
        // mpv leest vanaf zijn eigen threads; die blijven aan Java gekoppeld in plaats van bij elke keer opnieuw.
        Native.setCallbackThreadInitializer(opener, CallbackThreadInitializer(true, false, "nasi-mpv-lezen"))
        mpv.keep.add(this)
        checkNotNull(Mpv.api).mpv_stream_cb_add_ro(mpv.pointer, "nasi", null as Pointer?, opener)
    }
}
