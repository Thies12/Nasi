package nl.nasi.app.data.transfer

import kotlinx.serialization.Serializable
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

enum class TransferDirection { UPLOAD, DOWNLOAD }

enum class TransferState { WAITING, RUNNING, DONE, FAILED, CANCELLED }

/** Eén upload of download zoals de app hem toont. [total] is -1 als de grootte onbekend is. */
@Serializable
data class Transfer(
    val id: String,
    val name: String,
    val direction: TransferDirection,
    val bytes: Long = 0,
    val total: Long = -1,
    val state: TransferState = TransferState.WAITING,
    val error: String? = null,
)

/** Alles wat bewaard moet worden om een overdracht (opnieuw) uit te voeren. */
@Serializable
internal data class TransferRecord(
    val transfer: Transfer,
    /** Upload: het bestand op dit apparaat en de map op de NAS. */
    val sourceUri: String? = null,
    val folder: NasPath? = null,
    /** Download: het bestand op de NAS en de half geschreven regel in Downloads. */
    val entry: NasEntry? = null,
    val pendingUri: String? = null,
    val attempts: Int = 0,
)
