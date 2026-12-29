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
 * gebruikt worden en gooien [NasException]. Er is bewust geen algemeen verwijderen of hernoemen: een bestand kan
 * alleen verplaatst worden zonder iets te overschrijven, en alleen uit de prullenbak van Nasi echt weg.
 * Met [readOnly] wordt er nooit iets op de NAS gezet: alles wat schrijft weigert meteen.
 */
class NasClient(val account: NasAccount, private val readOnly: Boolean = false) : Closeable {
    private val session = SmbSessionHolder(account)

    /** Gooit een fout als de NAS niet bereikbaar is of de login niet klopt. */
    fun testLogin() = session.connect()

    /** Welke NAS dit is, onder welk adres ook; null als de NAS dat niet zegt. */
    fun serverId(): String? = session.serverId()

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
    fun canWrite(folder: NasPath): Boolean = !readOnly && mayAdd(folder)

    private fun mayAdd(folder: NasPath): Boolean = try {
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
        checkWritable()
        val target = newChild(parent, name)
        try {
            session.once(parent.share) { it.mkdir(target.smbPath) }
        } catch (error: NasException) {
            if (NasErrors.statusCode(error) != NasErrors.STATUS_NAME_COLLISION) throw error
            throw NasException(NasException.Reason.OTHER, "Er bestaat al iets met deze naam.", error)
        }
        return target
    }

    /** Maakt de mappen die nog ontbreken; wat er al is blijft staan. */
    fun createFolders(path: NasPath) {
        checkWritable()
        NasFolders(session).create(path)
    }

    /**
     * Verplaatst een bestand van precies [expectedSize] groot zonder iets te overschrijven en geeft de
     * nieuwe plek terug.
     */
    fun moveFile(from: NasPath, to: NasPath, expectedSize: Long): NasPath {
        checkWritable()
        return NasFileChanges(session).move(from, to, expectedSize)
    }

    /** Verwijdert een bestand echt; kan alleen in de prullenbak van Nasi. */
    fun deleteTrashed(path: NasPath, expectedSize: Long) {
        checkWritable()
        if (!NasTrash.contains(path)) {
            throw NasException(NasException.Reason.OTHER, "Alleen uit de prullenbak kan iets verwijderd worden.")
        }
        NasFileChanges(session).delete(path, expectedSize)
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
        modified: Long? = null,
    ): NasPath {
        checkWritable()
        newChild(folder, name)
        return NasUpload(session, folder, name, modified).run(input, size, onProgress, isCancelled)
    }

    /** De eerste [max] bytes van een bestand, of het hele bestand als dat kleiner is. Leest alleen. */
    fun readStart(path: NasPath, max: Int): ByteArray = openRead(path).use { file ->
        readAt(file, 0, minOf(file.size, max.toLong()).toInt())
    }

    /** De laatste [max] bytes van een bestand, of het hele bestand als dat kleiner is. Leest alleen. */
    fun readEnd(path: NasPath, max: Int): ByteArray = openRead(path).use { file ->
        val length = minOf(file.size, max.toLong()).toInt()
        readAt(file, file.size - length, length)
    }

    private fun readAt(file: NasFile, position: Long, length: Int): ByteArray {
        val bytes = ByteArray(length)
        var filled = 0
        while (filled < length) {
            val read = file.read(position + filled, bytes, filled, length - filled)
            if (read <= 0) throw NasException(NasException.Reason.INTERRUPTED)
            filled += read
        }
        return bytes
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

    private fun checkWritable() {
        if (readOnly) throw NasException(NasException.Reason.OTHER, "Deze testversie kan alleen kijken.")
    }

    private fun newChild(parent: NasPath, name: String): NasPath {
        if (!NasPath.isValidName(name)) throw NasException(NasException.Reason.OTHER, "Deze naam kan niet.")
        return parent.child(name)
    }
}
