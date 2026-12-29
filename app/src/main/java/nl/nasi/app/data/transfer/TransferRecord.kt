package nl.nasi.app.data.transfer

import kotlinx.serialization.Serializable
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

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
