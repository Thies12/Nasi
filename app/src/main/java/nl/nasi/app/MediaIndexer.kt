package nl.nasi.app

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.nasi.app.data.index.INDEX_VERSION
import nl.nasi.app.data.index.IndexStore
import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.index.MediaScanner
import nl.nasi.app.data.index.ScanProgress
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import java.io.IOException

/** Waar een scan bij hoort en hoe hij een map leest. */
class ScanSource(val account: NasAccount, val list: (NasPath) -> List<NasEntry>)

private const val STALE_MS = 6L * 60 * 60 * 1000
private const val PUBLISH_EVERY_MS = 1_000L

/**
 * Houdt de index van de ingelogde persoon bij. Is er nog geen volledige index, dan komt wat gevonden is al
 * tijdens de scan in beeld. Een volledige index blijft staan tot de nieuwe af is.
 */
class MediaIndexer(
    private val scope: CoroutineScope,
    private val store: IndexStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val parallel: Int = 4,
    private val source: () -> ScanSource?,
) {
    private var job: Job? = null

    private val current = MutableStateFlow<MediaIndex?>(null)
    val index: StateFlow<MediaIndex?> = current.asStateFlow()

    private val running = MutableStateFlow<ScanProgress?>(null)
    /** null als er niet gescand wordt. */
    val progress: StateFlow<ScanProgress?> = running.asStateFlow()

    private val failure = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = failure.asStateFlow()

    /** De map die open staat; de scan neemt die eerst. */
    @Volatile
    var focus: NasPath? = null

    internal fun load(account: NasAccount?) {
        if (account == null) return
        scope.launch(dispatcher) {
            val stored = store.load(account)
            current.compareAndSet(null, stored)
            val old = stored != null && stored.version < INDEX_VERSION
            if (stored == null || old || stored.partial || clock() - stored.scannedAt > STALE_MS) refresh()
        }
    }

    /** Zoekt wijzigingen; met [full] wordt elke map opnieuw gelezen. Doet niets als er al een scan loopt. */
    @Synchronized
    fun refresh(full: Boolean = false) {
        if (job?.isActive == true) return
        val from = source() ?: return
        failure.value = null
        running.value = ScanProgress(0, 0, "")
        job = scope.launch(dispatcher) { scan(from, full) }
    }

    /** Een map die net live gelezen is, staat meteen goed in de index. */
    fun folderListed(account: NasAccount, folder: NasPath, entries: List<NasEntry>) {
        // Vergelijken van een grote index hoort niet op de main thread.
        scope.launch(dispatcher) {
            val index = current.value ?: return@launch
            if (running.value != null || index.partial) return@launch
            val updated = index.withFolder(folder, entries)
            if (updated.items.toSet() == index.items.toSet() && updated.folders.toSet() == index.folders.toSet()) {
                return@launch
            }
            if (current.compareAndSet(index, updated)) runCatching { store.save(account, updated) }
        }
    }

    internal suspend fun clear() {
        job?.cancelAndJoin()
        current.value = null
        running.value = null
        failure.value = null
        focus = null
        store.clear()
    }

    private suspend fun CoroutineScope.scan(from: ScanSource, full: Boolean) {
        val shown = current.value
        // Alleen zonder volledige index tonen we tussenstanden; een eerdere halve blijft er zolang bij staan.
        val partials = if (shown == null || shown.partial) Partials(from.account, shown) else null
        val earlier = shown?.takeIf { !full && !it.partial && !it.truncated && it.version == INDEX_VERSION }
        try {
            val scanner = MediaScanner(from.list, clock = clock, parallel = parallel, focus = { focus })
            val found = scanner.scan(from.account.roots, earlier) { progress, items, folders ->
                running.value = progress
                if (isActive) partials?.offer(items, folders)
            }
            ensureActive()
            store.save(from.account, found)
            current.value = found
        } catch (error: NasException) {
            partials?.flush()
            failure.value = error.message
        } catch (error: IOException) {
            failure.value = NasException.Reason.OTHER.text
        } finally {
            running.value = null
        }
    }

    /** Laat hooguit eens per seconde zien wat er al is, en bewaart dat als onvolledig. */
    private inner class Partials(private val account: NasAccount, private val earlier: MediaIndex?) {
        private var publishedAt = 0L
        private var publishedCount = 0
        private var items: List<NasEntry> = emptyList()
        private var folders: List<NasEntry> = emptyList()

        fun offer(found: List<NasEntry>, foundFolders: List<NasEntry>) {
            if (found.size + foundFolders.size == publishedCount) return
            items = found
            folders = foundFolders
            if (publishedCount > 0 && clock() - publishedAt < PUBLISH_EVERY_MS) return
            flush()
        }

        fun flush() {
            val count = items.size + folders.size
            if (count == publishedCount) return
            publishedAt = clock()
            publishedCount = count
            fun merged(new: List<NasEntry>, old: List<NasEntry>?) =
                if (old.isNullOrEmpty()) new.toList() else (new + old).distinctBy { it.path }
            val index = MediaIndex(
                merged(items, earlier?.items),
                partial = true,
                folders = merged(folders, earlier?.folders),
                version = INDEX_VERSION,
            )
            current.value = index
            // Niet kunnen bewaren mag de scan niet stoppen.
            runCatching { store.save(account, index) }
        }
    }
}
