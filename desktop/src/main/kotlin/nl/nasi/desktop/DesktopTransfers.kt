package nl.nasi.desktop

import nl.nasi.app.data.nas.NasPath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.nasi.app.Transfers
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.transfer.Transfer
import nl.nasi.app.data.transfer.TransferDirection
import nl.nasi.app.data.transfer.TransferState
import java.io.File
import java.nio.file.Files
import java.util.UUID

/** Downloads naar Downloads\Nasi en uploads, een tegelijk. Na afsluiten begint de lijst leeg. */
class DesktopTransfers(
    private val scope: CoroutineScope,
    private val folder: () -> File,
    private val client: () -> NasClient?,
) : Transfers {
    private val list = MutableStateFlow<List<Transfer>>(emptyList())
    override val transfers: StateFlow<List<Transfer>> = list
    private val entries = HashMap<String, NasEntry>()
    private val uploads = HashMap<String, Pair<NasPath, File>>()
    private val jobs = HashMap<String, Job>()
    private val one = Mutex()

    override fun enqueueDownloads(entries: List<NasEntry>) = entries.forEach { entry ->
        val id = UUID.randomUUID().toString()
        this.entries[id] = entry
        list.update { it + Transfer(id, entry.name, TransferDirection.DOWNLOAD, total = entry.size) }
        start(id)
    }

    /** Zet bestanden in [folder]; de NAS overschrijft nooit, een dubbele naam krijgt een nummer. */
    fun enqueueUploads(folder: NasPath, files: List<File>) = files.forEach { file ->
        val id = UUID.randomUUID().toString()
        uploads[id] = folder to file
        list.update { it + Transfer(id, file.name, TransferDirection.UPLOAD, total = file.length()) }
        start(id)
    }

    override fun cancel(id: String) {
        jobs.remove(id)?.cancel()
        change(id) { it.copy(state = TransferState.CANCELLED) }
    }

    override fun retry(id: String) {
        change(id) { it.copy(state = TransferState.WAITING, bytes = 0, error = null) }
        start(id)
    }

    override fun clearFinished() = list.update { all ->
        all.filter { it.state == TransferState.WAITING || it.state == TransferState.RUNNING }
    }

    suspend fun cancelAll() {
        val running = jobs.values.toList()
        jobs.clear()
        running.forEach { it.cancelAndJoin() }
        list.value = emptyList()
    }

    private fun change(id: String, how: (Transfer) -> Transfer) =
        list.update { all -> all.map { if (it.id == id) how(it) else it } }

    private fun start(id: String) {
        val entry = entries[id]
        val upload = uploads[id]
        if (entry == null && upload == null) return
        jobs[id] = scope.launch(Dispatchers.IO) {
            one.withLock {
                change(id) { it.copy(state = TransferState.RUNNING) }
                try {
                    if (entry != null) fetch(id, entry) else send(id, upload!!.first, upload.second)
                    change(id) { it.copy(state = TransferState.DONE, bytes = it.total) }
                } catch (error: Exception) {
                    // Geannuleerd: de stand staat al goed.
                    ensureActive()
                    change(id) { it.copy(state = TransferState.FAILED, error = error.message ?: "Dit lukte niet.") }
                }
            }
        }
    }

    private fun CoroutineScope.send(id: String, folder: NasPath, file: File) {
        val nas = checkNotNull(client()) { "Je bent niet ingelogd." }
        var shown = 0L
        file.inputStream().use { input ->
            nas.upload(folder, file.name, input, file.length(), onProgress = { bytes ->
                if (bytes - shown > STEP) {
                    shown = bytes
                    change(id) { it.copy(bytes = bytes) }
                }
            }, isCancelled = { !isActive }, modified = file.lastModified())
        }
    }

    /** Eerst onder een tijdelijke naam, zodat er nooit een half bestand onder de echte naam staat. */
    private suspend fun CoroutineScope.fetch(id: String, entry: NasEntry) {
        val nas = checkNotNull(client()) { "Je bent niet ingelogd." }
        val target = folder().apply { mkdirs() }
        val part = File.createTempFile("nasi-", ".part", target)
        try {
            var shown = 0L
            part.outputStream().use { out ->
                nas.download(entry.path, out, onProgress = { bytes ->
                    if (bytes - shown > STEP) {
                        shown = bytes
                        change(id) { it.copy(bytes = bytes) }
                    }
                }, isCancelled = { !isActive })
            }
            val place = freePlace(target, entry.name)
            Files.move(part.toPath(), place.toPath())
            if (needsMark(entry.name)) markFromElsewhere(place)
        } finally {
            part.delete()
        }
    }

    private companion object {
        const val STEP = 256 * 1024L
    }
}
