package nl.nasi.app.data.nas

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.share.DiskShare
import com.hierynomus.smbj.share.File
import java.util.EnumSet

private const val MAX_NAMES = 1000

/** Eén bestand verplaatsen of verwijderen, pas na controle dat het echt dat bestand is. */
internal class NasFileChanges(private val session: SmbSessionHolder) {

    fun move(from: NasPath, to: NasPath, expectedSize: Long): NasPath {
        checkNames(from)
        checkNames(to)
        if (from.share != to.share) throw NasException(NasException.Reason.OTHER, "Verplaatsen kan alleen binnen een map.")
        // De laatst geprobeerde naam, om na een weggevallen verbinding te kunnen kijken.
        var tried: NasPath? = null
        return try {
            session.once(from.share) { share ->
                open(share, from).use { file ->
                    checkFile(file, expectedSize)
                    renameToFree(file, to) { tried = it }
                }
            }
        } catch (error: NasException) {
            val target = tried
            if (error.reason != NasException.Reason.INTERRUPTED || target == null) throw error
            if (!movedAnyway(from, target, expectedSize)) throw error
            target
        }
    }

    /** Is het oude bestand weg en staat het op de nieuwe plek, dan is het verplaatsen toch gelukt. */
    private fun movedAnyway(from: NasPath, target: NasPath, expectedSize: Long): Boolean = runCatching {
        session.retrying(from.share) { share ->
            !share.fileExists(from.smbPath) && share.fileExists(target.smbPath) &&
                share.getFileInformation(target.smbPath).standardInformation.endOfFile == expectedSize
        }
    }.getOrDefault(false)

    fun delete(path: NasPath, expectedSize: Long) {
        session.once(path.share) { share ->
            open(share, path).use { file ->
                checkFile(file, expectedSize)
                file.deleteOnClose()
            }
        }
    }

    private fun open(share: DiskShare, path: NasPath): File = share.openFile(
        path.smbPath,
        EnumSet.of(AccessMask.GENERIC_READ, AccessMask.DELETE),
        null,
        SMB2ShareAccess.ALL,
        SMB2CreateDisposition.FILE_OPEN,
        null,
    )

    private fun checkNames(path: NasPath) {
        if (path.isRoot || !path.path.split('/').all { NasPath.isValidName(it) }) {
            throw NasException(NasException.Reason.OTHER, "Deze naam kan niet.")
        }
    }

    private fun checkFile(file: File, expectedSize: Long) {
        val info = file.fileInformation.standardInformation
        if (info.isDirectory || info.endOfFile != expectedSize) {
            throw NasException(NasException.Reason.OTHER, "Het bestand op de NAS is veranderd; er is niets gedaan.")
        }
    }

    private fun renameToFree(file: File, to: NasPath, onTry: (NasPath) -> Unit): NasPath {
        val folder = checkNotNull(to.parent)
        for (attempt in 0 until MAX_NAMES) {
            val target = folder.child(NameCollision.candidate(to.name, attempt))
            onTry(target)
            try {
                file.rename(target.smbPath, false)
                return target
            } catch (error: Exception) {
                if (NasErrors.statusCode(error) != NasErrors.STATUS_NAME_COLLISION) throw error
            }
        }
        throw NasException(NasException.Reason.OTHER, "Er staan al te veel bestanden met deze naam.")
    }
}
