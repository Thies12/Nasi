package nl.nasi.app.data.transfer

import android.content.Context
import android.net.Uri
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException

/** Voert één overdracht uit. Blokkeert. */
internal class TransferRunner(context: Context, private val store: TransferStore) {
    private val resolver = context.contentResolver

    fun run(client: NasClient, record: TransferRecord, onProgress: (Long) -> Unit, isCancelled: () -> Boolean) {
        when (record.transfer.direction) {
            TransferDirection.UPLOAD -> upload(client, record, onProgress, isCancelled)
            TransferDirection.DOWNLOAD -> download(client, record, onProgress, isCancelled)
        }
    }

    private fun upload(client: NasClient, record: TransferRecord, onProgress: (Long) -> Unit, isCancelled: () -> Boolean) {
        val uri = Uri.parse(checkNotNull(record.sourceUri))
        val size = record.transfer.total.takeIf { it >= 0 }
        val input = try {
            checkNotNull(resolver.openInputStream(uri))
        } catch (error: Exception) {
            throw NasException(NasException.Reason.OTHER, "Het gekozen bestand is niet meer te openen.", error)
        }
        input.use {
            client.upload(checkNotNull(record.folder), record.transfer.name, it, size, onProgress, isCancelled)
        }
    }

    private fun download(client: NasClient, record: TransferRecord, onProgress: (Long) -> Unit, isCancelled: () -> Boolean) {
        val id = record.transfer.id
        // Restant van een poging die halverwege gestopt is.
        record.pendingUri?.let { resolver.removeDownload(Uri.parse(it)) }
        val target = resolver.createPendingDownload(record.transfer.name)
            ?: throw NasException(NasException.Reason.OTHER, "Kan niet opslaan in Downloads.")
        store.update(id) { it.copy(pendingUri = target.toString()) }
        var finished = false
        try {
            checkNotNull(resolver.openOutputStream(target)).use { output ->
                client.download(checkNotNull(record.entry).path, output, onProgress, isCancelled)
            }
            resolver.publishDownload(target)
            finished = true
        } finally {
            if (!finished) resolver.removeDownload(target)
            store.update(id) { it.copy(pendingUri = null) }
        }
    }
}
