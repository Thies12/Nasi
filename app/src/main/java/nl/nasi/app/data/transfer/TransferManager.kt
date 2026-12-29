package nl.nasi.app.data.transfer

import nl.nasi.app.Transfers
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import java.io.File
import java.util.UUID
import java.util.concurrent.CancellationException

/** Beheert de wachtrij met uploads en downloads. */
class TransferManager(private val context: Context, private val client: () -> NasClient?) : Transfers {
    private val store = TransferStore(File(context.filesDir, "transfers.json"))
    private val scheduler = TransferScheduler(context)
    private val runner = TransferRunner(context, store)
    private val running = Mutex()

    override val transfers: Flow<List<Transfer>> = store.transfers

    fun enqueueUploads(uris: List<Uri>, folder: NasPath) = enqueue(uris.map { uploadRecord(it, folder) })

    /** Mappen worden overgeslagen. */
    override fun enqueueDownloads(entries: List<NasEntry>) =
        enqueue(entries.filterNot { it.isFolder }.map { downloadRecord(it) })

    override fun cancel(id: String) = store.updateTransfer(id) {
        if (it.state == TransferState.WAITING || it.state == TransferState.RUNNING) {
            it.copy(state = TransferState.CANCELLED, error = null)
        } else {
            it
        }
    }

    /** Alleen mislukte en geannuleerde overdrachten, zodat er niets dubbel komt. */
    override fun retry(id: String) {
        val state = store.find(id)?.transfer?.state
        if (state != TransferState.FAILED && state != TransferState.CANCELLED) return
        store.update(id) {
            val reset = it.transfer.copy(state = TransferState.WAITING, bytes = 0, error = null)
            it.copy(transfer = reset, attempts = 0)
        }
        scheduler.start()
    }

    override fun clearFinished() = store.removeIf {
        it.transfer.state != TransferState.WAITING && it.transfer.state != TransferState.RUNNING
    }

    /** Bij het starten van de app: ga verder met wat nog open stond. */
    fun resume() {
        if (nextWaiting() != null) scheduler.start()
    }

    /** Stopt alles, wacht even tot de lopende overdracht opgeruimd heeft en leegt de lijst. */
    internal suspend fun cancelAll() {
        store.all().forEach { cancel(it.transfer.id) }
        withTimeoutOrNull(STOP_TIMEOUT_MS) { running.withLock { } }
        scheduler.stop()
        store.removeIf { true }
    }

    /** RUNNING telt mee: dat is blijven hangen toen de app gestopt werd. */
    internal fun nextWaiting(): Transfer? = store.all().map { it.transfer }
        .firstOrNull { it.state == TransferState.WAITING || it.state == TransferState.RUNNING }

    /** Geeft true als de wachtrij later opnieuw geprobeerd moet worden. */
    internal suspend fun execute(next: Transfer, onUpdate: (Transfer) -> Unit, isStopped: () -> Boolean): Boolean =
        running.withLock {
            val record = store.find(next.id) ?: return false
            if (record.transfer.state == TransferState.CANCELLED) return false
            val nas = client()
            if (nas == null) {
                // Niet blijven proberen: zonder login komt deze nooit aan de beurt.
                finish(next.id, TransferState.FAILED, "Je bent niet ingelogd.")
                return false
            }
            store.updateTransfer(next.id) { it.copy(state = TransferState.RUNNING, bytes = 0, error = null) }
            val isCancelled = { isStopped() || isCancelledByUser(next.id) }
            try {
                runner.run(nas, record, progressReporter(next.id, onUpdate), isCancelled)
                finish(next.id, TransferState.DONE, null)
                false
            } catch (_: CancellationException) {
                // Door Android gestopt: later verder. Door de gebruiker: blijft geannuleerd.
                if (!isCancelledByUser(next.id)) finish(next.id, TransferState.WAITING, null)
                false
            } catch (error: Exception) {
                fail(record, error)
            }
        }

    private fun isCancelledByUser(id: String): Boolean =
        store.find(id)?.transfer?.state.let { it == null || it == TransferState.CANCELLED }

    private fun fail(record: TransferRecord, error: Exception): Boolean {
        val id = record.transfer.id
        if (isCancelledByUser(id)) return false
        val nasError = error as? NasException
        val attempts = record.attempts + 1
        val again = nasError != null && shouldRetry(nasError.reason, attempts)
        store.update(id) { it.copy(attempts = attempts) }
        val message = nasError?.message ?: NasException.Reason.OTHER.text
        finish(id, if (again) TransferState.WAITING else TransferState.FAILED, message)
        return again
    }

    private fun finish(id: String, state: TransferState, error: String?) = store.updateTransfer(id) {
        val bytes = if (state == TransferState.DONE && it.total >= 0) it.total else it.bytes
        it.copy(state = state, bytes = bytes, error = error)
    }

    /** Niet bij elk blok bijwerken: een paar keer per seconde is genoeg. */
    private fun progressReporter(id: String, onUpdate: (Transfer) -> Unit): (Long) -> Unit {
        var last = 0L
        return { bytes ->
            val now = SystemClock.elapsedRealtime()
            if (now - last >= PROGRESS_INTERVAL_MS) {
                last = now
                store.progress(id, bytes)
                store.find(id)?.let { onUpdate(it.transfer) }
            }
        }
    }

    private fun enqueue(records: List<TransferRecord>) {
        if (records.isEmpty()) return
        store.add(records)
        scheduler.start()
    }

    private fun uploadRecord(uri: Uri, folder: NasPath): TransferRecord {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val info = context.contentResolver.fileInfo(uri)
        val transfer = Transfer(newId(), NasPath.safeName(info.name), TransferDirection.UPLOAD, total = info.size ?: -1)
        return TransferRecord(transfer, sourceUri = uri.toString(), folder = folder)
    }

    private fun downloadRecord(entry: NasEntry): TransferRecord {
        val transfer = Transfer(newId(), entry.name, TransferDirection.DOWNLOAD, total = entry.size)
        return TransferRecord(transfer, entry = entry)
    }

    private fun newId() = UUID.randomUUID().toString()

    private companion object {
        const val PROGRESS_INTERVAL_MS = 300L
        const val STOP_TIMEOUT_MS = 10_000L
    }
}
