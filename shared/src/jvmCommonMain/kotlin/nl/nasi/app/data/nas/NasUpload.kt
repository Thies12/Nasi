package nl.nasi.app.data.nas

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msdtyp.FileTime
import com.hierynomus.msfscc.fileinformation.FileBasicInformation
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import java.io.InputStream
import java.util.EnumSet
import java.util.UUID

/**
 * Eén upload: eerst naar een verborgen tijdelijk bestand, daarna hernoemen naar een vrije naam.
 * Er wordt nooit iets overschreven, en alleen het eigen tijdelijke bestand wordt opgeruimd.
 */
internal class NasUpload(
    private val session: SmbSessionHolder,
    private val folder: NasPath,
    private val name: String,
    /** Wijzigdatum die het bestand op de NAS krijgt, of null voor nu. */
    private val modified: Long? = null,
) {
    private val temp = folder.child(".nasi-${UUID.randomUUID()}.part")
    private var created = false

    fun run(input: InputStream, size: Long?, onProgress: (Long) -> Unit, isCancelled: () -> Boolean): NasPath {
        try {
            return session.once(folder.share) { share ->
                val file = createTemp(share)
                try {
                    copy(input, file, size, onProgress, isCancelled)
                    checkNotCancelled(isCancelled)
                    applyModified(file)
                    moveIntoPlace(share, file)
                } finally {
                    if (share.isConnected) runCatching { file.close() }
                }
            }
        } catch (error: Throwable) {
            if (created) removeTemp()
            throw error
        }
    }

    private fun createTemp(share: DiskShare): File = share.openFile(
        temp.smbPath,
        EnumSet.of(AccessMask.GENERIC_WRITE, AccessMask.DELETE),
        null,
        SMB2ShareAccess.ALL,
        SMB2CreateDisposition.FILE_CREATE,
        null,
    ).also { created = true }

    private fun copy(
        input: InputStream,
        file: File,
        size: Long?,
        onProgress: (Long) -> Unit,
        isCancelled: () -> Boolean,
    ) {
        val buffer = ByteArray(CHUNK_SIZE)
        var written = 0L
        while (true) {
            checkNotCancelled(isCancelled)
            val read = readLocal(input, buffer)
            if (read == 0) break
            file.write(buffer, written, 0, read)
            written += read
            onProgress(written)
        }
        if (size != null && written < size) {
            throw NasException(NasException.Reason.OTHER, "Het bestand kon niet helemaal gelezen worden.")
        }
    }

    /** Alleen op het eigen tijdelijke bestand. Lukt het niet, dan is de upload nog steeds goed. */
    private fun applyModified(file: File) {
        val time = modified?.takeIf { it > 0 } ?: return
        val keep = FileBasicInformation.DONT_SET
        runCatching { file.setFileInformation(FileBasicInformation(keep, keep, FileTime.ofEpochMillis(time), keep, 0L)) }
    }

    private fun moveIntoPlace(share: DiskShare, file: File): NasPath {
        for (attempt in 0 until MAX_NAMES) {
            val target = folder.child(NameCollision.candidate(name, attempt))
            try {
                file.rename(target.smbPath, false)
                created = false
                return target
            } catch (error: Exception) {
                if (NasErrors.statusCode(error) == NasErrors.STATUS_NAME_COLLISION) continue
                if (renamedAnyway(error, target)) return target
                throw error
            }
        }
        throw NasException(NasException.Reason.OTHER, "Er staan al te veel bestanden met deze naam.")
    }

    /** Viel de verbinding weg tijdens het hernoemen, kijk dan of het toch gelukt is. */
    private fun renamedAnyway(error: Exception, target: NasPath): Boolean {
        if (NasErrors.map(error).reason != NasException.Reason.INTERRUPTED) return false
        val done = runCatching {
            session.retrying(folder.share) { !it.fileExists(temp.smbPath) && it.fileExists(target.smbPath) }
        }.getOrDefault(false)
        if (done) created = false
        return done
    }

    private fun removeTemp() {
        runCatching { session.retrying(folder.share) { it.rm(temp.smbPath) } }
    }

    private companion object {
        const val MAX_NAMES = 1000
    }
}
