package nl.nasi.app.data.media

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.key.Keyer
import coil3.request.Options
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import okio.buffer

/** Verandert het bestand, de persoon of de NAS, dan verandert de sleutel. */
private fun cacheKey(client: NasClient?, entry: NasEntry): String = with(entry) {
    "${client?.account?.host}|${client?.account?.user}|${path.toUriString()}|$modified|$size"
}

class NasImageKeyer(private val client: () -> NasClient?) : Keyer<NasEntry> {
    override fun key(data: NasEntry, options: Options): String = cacheKey(client(), data)
}

/** Haalt foto's en miniaturen van de NAS en bewaart ze in de schijfcache van Coil. */
class NasImageFetcher(
    private val entry: NasEntry,
    private val client: () -> NasClient?,
    private val diskCache: DiskCache,
    private val gate: Semaphore,
    private val locks: Array<Mutex>,
) : Fetcher {

    override suspend fun fetch(): FetchResult = withContext(Dispatchers.IO) {
        val nas = client() ?: throw NasException(NasException.Reason.OTHER, "Je bent niet ingelogd.")
        val key = cacheKey(nas, entry)
        // Twee plekken op het scherm kunnen hetzelfde plaatje vragen: één haalt, de ander wacht.
        cached(key, DataSource.DISK) ?: locks[Math.floorMod(key.hashCode(), locks.size)].withLock {
            cached(key, DataSource.DISK) ?: gate.withPermit {
                ensureActive()
                download(nas, key)
                cached(key, DataSource.NETWORK) ?: throw NasException(NasException.Reason.OTHER, "Geen afbeelding.")
            }
        }
    }

    private fun cached(key: String, from: DataSource): FetchResult? {
        val snapshot = diskCache.openSnapshot(key) ?: return null
        val source = ImageSource(snapshot.data, diskCache.fileSystem, key, snapshot)
        return SourceFetchResult(source, mimeType = null, dataSource = from)
    }

    private suspend fun download(nas: NasClient, key: String) = withContext(Dispatchers.IO) {
        // null: de cache kan dit nu niet schrijven.
        val editor = diskCache.openEditor(key) ?: return@withContext
        var finished = false
        try {
            diskCache.fileSystem.sink(editor.data).buffer().use { sink ->
                writeArtwork(nas, entry, sink.outputStream()) { !isActive }
            }
            editor.commit()
            finished = true
        } finally {
            if (!finished) editor.abort()
        }
    }

    class Factory(private val client: () -> NasClient?) : Fetcher.Factory<NasEntry> {
        private val gate = Semaphore(MAX_LOADS)
        private val locks = Array(LOCKS) { Mutex() }

        override fun create(data: NasEntry, options: Options, imageLoader: ImageLoader): Fetcher? {
            val diskCache = imageLoader.diskCache ?: return null
            return NasImageFetcher(data, client, diskCache, gate, locks)
        }
    }

    private companion object {
        const val MAX_LOADS = 3
        const val LOCKS = 32
    }
}
