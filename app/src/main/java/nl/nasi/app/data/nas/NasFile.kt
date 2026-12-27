package nl.nasi.app.data.nas

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import java.io.Closeable
import java.util.EnumSet

/** Een geopend bestand om willekeurige stukken uit te lezen. */
class NasFile internal constructor(
    private val session: SmbSessionHolder,
    val path: NasPath,
) : Closeable {
    private var handle: File? = null
    private var closed = false

    val size: Long = session.retrying(path.share) { share ->
        open(share).fileInformation.standardInformation.endOfFile
    }

    /** Leest maximaal [length] bytes vanaf [position]. Geeft -1 aan het einde. */
    @Synchronized
    fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int {
        if (closed) throw NasException(NasException.Reason.OTHER, "Het bestand is al gesloten.")
        if (length == 0) return 0
        if (position >= size) return -1
        return try {
            readOnce(position, buffer, offset, length)
        } catch (error: NasException) {
            if (error.reason != NasException.Reason.INTERRUPTED) throw error
            handle = null
            readOnce(position, buffer, offset, length)
        }
    }

    private fun readOnce(position: Long, buffer: ByteArray, offset: Int, length: Int): Int =
        session.once(path.share) { share ->
            // Een handle van een oude verbinding is waardeloos: dan opnieuw openen.
            val file = handle?.takeIf { it.diskShare === share } ?: open(share)
            file.read(buffer, position, offset, length)
        }

    private fun open(share: DiskShare): File = share.openFile(
        path.smbPath,
        EnumSet.of(AccessMask.GENERIC_READ),
        null,
        SMB2ShareAccess.ALL,
        SMB2CreateDisposition.FILE_OPEN,
        null,
    ).also { handle = it }

    @Synchronized
    override fun close() {
        closed = true
        val file = handle ?: return
        handle = null
        if (file.diskShare.isConnected) runCatching { file.close() }
    }
}
