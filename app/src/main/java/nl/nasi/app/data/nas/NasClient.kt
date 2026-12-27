package nl.nasi.app.data.nas

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.util.EnumSet

/**
 * De toegang tot de NAS. Alle functies blokkeren (niet op de main thread aanroepen), mogen tegelijk
 * gebruikt worden en gooien [NasException]. Er is bewust geen verwijderen of hernoemen.
 */
class NasClient(val account: NasAccount) : Closeable {
    private val session = SmbSessionHolder(account)

    /** Gooit een fout als de NAS niet bereikbaar is of de login niet klopt. */
    fun testLogin() = session.connect()

    fun checkShare(share: String) {
        session.retrying(share) { it.list("") }
    }

    /** De gedeelde mappen op de NAS, of null als de NAS de lijst niet wil geven. */
    fun listShares(): List<NasShare>? = ShareDiscovery(session).find()

    /** Mappen eerst, natuurlijk gesorteerd, zonder verborgen bestanden. */
    fun list(path: NasPath): List<NasEntry> =
        toEntries(path, session.retrying(path.share) { it.list(path.smbPath) })

    fun stat(path: NasPath): NasEntry = session.retrying(path.share) { share ->
        val info = share.getFileInformation(path.smbPath)
        val isFolder = info.standardInformation.isDirectory
        NasEntry(
            path = path,
            isFolder = isFolder,
            size = if (isFolder) 0L else info.standardInformation.endOfFile,
            modified = info.basicInformation.lastWriteTime.toEpochMillis(),
        )
    }

    fun openRead(path: NasPath): NasFile = NasFile(session, path)

    /** Vraagt de NAS of hier iets toegevoegd mag worden. Verandert niets. */
    fun canWrite(folder: NasPath): Boolean = try {
        session.retrying(folder.share) { share ->
            share.openDirectory(
                folder.smbPath,
                EnumSet.of(AccessMask.FILE_ADD_FILE),
                null,
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null,
            ).close()
        }
        true
    } catch (error: NasException) {
        if (error.reason != NasException.Reason.NO_ACCESS) throw error
        false
    }

    fun createFolder(parent: NasPath, name: String): NasPath {
        val target = newChild(parent, name)
        try {
            session.once(parent.share) { it.mkdir(target.smbPath) }
        } catch (error: NasException) {
            if (NasErrors.statusCode(error) != NasErrors.STATUS_NAME_COLLISION) throw error
            throw NasException(NasException.Reason.OTHER, "Er bestaat al iets met deze naam.", error)
        }
        return target
    }

    /**
     * Zet [input] in [folder] zonder iets te overschrijven en geeft de uiteindelijke plek terug.
     * Bij annuleren volgt een CancellationException. [input] wordt niet gesloten.
     */
    fun upload(
        folder: NasPath,
        name: String,
        input: InputStream,
        size: Long?,
        onProgress: (Long) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ): NasPath {
        newChild(folder, name)
        return NasUpload(session, folder, name).run(input, size, onProgress, isCancelled)
    }

    /** Kopieert een bestand naar [output]. [output] wordt niet gesloten. */
    fun download(
        path: NasPath,
        output: OutputStream,
        onProgress: (Long) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ) {
        openRead(path).use { file ->
            val buffer = ByteArray(CHUNK_SIZE)
            var position = 0L
            while (position < file.size) {
                checkNotCancelled(isCancelled)
                val read = file.read(position, buffer, 0, buffer.size)
                if (read <= 0) throw NasException(NasException.Reason.INTERRUPTED)
                writeLocal(output, buffer, read)
                position += read
                onProgress(position)
            }
        }
    }

    override fun close() = session.close()

    private fun newChild(parent: NasPath, name: String): NasPath {
        if (!NasPath.isValidName(name)) throw NasException(NasException.Reason.OTHER, "Deze naam kan niet.")
        return parent.child(name)
    }
}
