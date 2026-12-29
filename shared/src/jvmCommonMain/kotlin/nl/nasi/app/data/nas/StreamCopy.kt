package nl.nasi.app.data.nas

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.CancellationException

internal const val CHUNK_SIZE = 1024 * 1024

internal fun checkNotCancelled(isCancelled: () -> Boolean) {
    if (isCancelled()) throw CancellationException("Geannuleerd")
}

/** Vult [buffer] zo ver mogelijk vanuit een bestand op dit apparaat. */
internal fun readLocal(input: InputStream, buffer: ByteArray): Int = try {
    var total = 0
    while (total < buffer.size) {
        val read = input.read(buffer, total, buffer.size - total)
        if (read < 0) break
        total += read
    }
    total
} catch (error: IOException) {
    throw NasException(NasException.Reason.OTHER, "Kan het bestand op dit apparaat niet lezen.", error)
}

internal fun writeLocal(output: OutputStream, buffer: ByteArray, length: Int) {
    try {
        output.write(buffer, 0, length)
    } catch (error: IOException) {
        val full = error.message?.contains("ENOSPC") == true || error.message?.contains("space", true) == true
        if (full) throw NasException(NasException.Reason.NO_SPACE, "Er is te weinig ruimte op dit apparaat.", error)
        throw NasException(NasException.Reason.OTHER, "Kan niet opslaan op dit apparaat.", error)
    }
}
