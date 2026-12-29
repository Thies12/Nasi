package nl.nasi.app.data.transfer

import kotlinx.serialization.Serializable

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
