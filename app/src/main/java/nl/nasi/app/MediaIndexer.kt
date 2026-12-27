package nl.nasi.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nl.nasi.app.data.index.IndexStore
import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.index.MediaScanner
import nl.nasi.app.data.index.ScanProgress
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import java.io.IOException

/** Houdt de media-index van de ingelogde persoon bij. */
class MediaIndexer(
    private val scope: CoroutineScope,
    private val store: IndexStore,
    private val client: () -> NasClient?,
) {
    private var job: Job? = null

    private val current = MutableStateFlow<MediaIndex?>(null)
    val index: StateFlow<MediaIndex?> = current.asStateFlow()

    private val running = MutableStateFlow<ScanProgress?>(null)
    /** null als er niet gescand wordt. */
    val progress: StateFlow<ScanProgress?> = running.asStateFlow()

    private val failure = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = failure.asStateFlow()

    internal fun load(account: NasAccount?) {
        if (account == null) return
        scope.launch(Dispatchers.IO) {
            val stored = store.load(account)
            current.compareAndSet(null, stored)
            if (stored == null || System.currentTimeMillis() - stored.scannedAt > STALE_MS) refresh()
        }
    }

    /** Scant opnieuw. Doet niets als er al een scan loopt. */
    @Synchronized
    fun refresh() {
        if (job?.isActive == true) return
        val nas = client() ?: return
        failure.value = null
        running.value = ScanProgress(0, 0, "")
        job = scope.launch(Dispatchers.IO) { scan(nas) }
    }

    internal suspend fun clear() {
        job?.cancelAndJoin()
        current.value = null
        running.value = null
        failure.value = null
        store.clear()
    }

    private suspend fun CoroutineScope.scan(nas: NasClient) {
        try {
            val found = MediaScanner(nas::list).scan(nas.account.roots) { running.value = it }
            ensureActive()
            store.save(nas.account, found)
            current.value = found
        } catch (error: NasException) {
            failure.value = error.message
        } catch (error: IOException) {
            failure.value = NasException.Reason.OTHER.text
        } finally {
            running.value = null
        }
    }

    private companion object {
        const val STALE_MS = 6L * 60 * 60 * 1000
    }
}
