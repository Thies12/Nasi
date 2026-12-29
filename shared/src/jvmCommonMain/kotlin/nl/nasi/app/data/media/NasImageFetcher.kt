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
import coil3.size.Size
import coil3.size.pxOrElse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import okio.Buffer
import okio.FileSystem
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

private const val MAX_LOADS = 3
private const val LOCKS = 32

internal fun loggedIn(client: NasClient?): NasClient =
    client ?: throw NasException(NasException.Reason.OTHER, "Je bent niet ingelogd.")

internal fun noPicture(): Nothing = throw NasException(NasException.Reason.OTHER, "Geen afbeelding.")

private fun wantsLarge(size: Size): Boolean =
    size == Size.ORIGINAL || needsLarge(size.width.pxOrElse { 0 }, size.height.pxOrElse { 0 })

/** Een paar bestanden tegelijk, en hetzelfde bestand nooit twee keer tegelijk. */
internal class LoadGate(permits: Int = MAX_LOADS) {
    private val gate = Semaphore(permits)
    private val locks = Array(LOCKS) { Mutex() }

    suspend fun <T> loading(key: String, cached: () -> T?, load: suspend () -> T): T =
        cached() ?: locks[Math.floorMod(key.hashCode(), locks.size)].withLock {
            cached() ?: gate.withPermit { load() }
        }
}

/** Hoeveel plaatjes er nu geladen worden; de achtergrond wacht daarop. */
internal class LoadCount {
    private val running = AtomicInteger()
    val active: Boolean get() = running.get() > 0

    suspend fun <T> counting(load: suspend () -> T): T {
        running.incrementAndGet()
        try {
            return load()
        } finally {
            running.decrementAndGet()
        }
    }
}

private fun DiskCache.result(key: String, from: DataSource): FetchResult? {
    val snapshot = openSnapshot(key) ?: return null
    val source = ImageSource(snapshot.data, fileSystem, key, snapshot)
    return SourceFetchResult(source, mimeType = null, dataSource = from)
}

/** Schrijft met [write] onder [key]; doet niets als de cache dat nu niet kan. */
internal fun DiskCache.put(key: String, write: (okio.BufferedSink) -> Unit) {
    val editor = openEditor(key) ?: return
    var finished = false
    try {
        fileSystem.write(editor.data) { write(this) }
        editor.commit()
        finished = true
    } finally {
        if (!finished) editor.abort()
    }
}

class NasImageKeyer(private val client: () -> NasClient?) : Keyer<NasEntry> {
    override fun key(data: NasEntry, options: Options): String = cacheKey(client()?.account?.user, data)
}

/** De maat hoort bij de sleutel, anders krijgt een groot vlak de kleine uit het geheugen. */
class ThumbKeyer(private val client: () -> NasClient?) : Keyer<Thumb> {
    override fun key(data: Thumb, options: Options): String =
        cacheKey(client()?.account?.user, data.entry) + "|" + if (wantsLarge(options.size)) "groot" else "klein"
}

/** Haalt een foto in zijn geheel van de NAS, voor groot in beeld, en bewaart hem in de cache van Coil. */
class NasImageFetcher private constructor(
    private val entry: NasEntry,
    private val client: () -> NasClient?,
    private val originals: DiskCache,
    private val gate: LoadGate,
    private val count: LoadCount,
) : Fetcher {

    override suspend fun fetch(): FetchResult = count.counting { load() }

    private suspend fun load(): FetchResult = withContext(Dispatchers.IO) {
        val nas = loggedIn(client())
        val key = cacheKey(nas.account.user, entry)
        gate.loading(key, { originals.result(key, DataSource.DISK) }) {
            ensureActive()
            originals.put(key) { sink ->
                nas.download(entry.path, sink.outputStream(), isCancelled = { !isActive })
            }
            originals.result(key, DataSource.NETWORK) ?: noPicture()
        }
    }

    internal class Factory(
        private val client: () -> NasClient?,
        private val gate: LoadGate,
        private val count: LoadCount,
    ) : Fetcher.Factory<NasEntry> {
        override fun create(data: NasEntry, options: Options, imageLoader: ImageLoader): Fetcher? {
            val originals = imageLoader.diskCache ?: return null
            return NasImageFetcher(data, client, originals, gate, count)
        }
    }
}

/**
 * Een miniatuur uit de eigen cache, of na een keer lezen gemaakt. Is er zeker geen plaatje, dan komt daar een
 * merkteken voor, zodat het bestand niet nog eens gelezen wordt.
 */
class ThumbFetcher private constructor(
    private val entry: NasEntry,
    private val large: Boolean,
    private val client: () -> NasClient?,
    private val thumbs: DiskCache,
    private val originals: DiskCache?,
    private val temp: File,
    private val gate: LoadGate,
    private val previews: QuickPreviews,
    private val count: LoadCount,
) : Fetcher {

    override suspend fun fetch(): FetchResult = count.counting { load() }

    private suspend fun load(): FetchResult = withContext(Dispatchers.IO) {
        val nas = loggedIn(client())
        val base = cacheKey(nas.account.user, entry)
        val none = "$base|$NO_PICTURE"
        fun stored(): FetchResult? {
            thumbs.openSnapshot(none)?.use { noPicture() }
            return thumbs.result("$base|${if (large) LARGE_THUMB else SMALL_THUMB}", DataSource.DISK)
        }
        // Een grote ingebakken miniatuur is meteen de kleine; dan hoeft niet de hele foto gehaald te worden.
        val hasOriginal = originals?.openSnapshot(base)?.use { true } ?: false
        if (readsStartFirst(entry, large, hasOriginal) && stored() == null) previews.load(nas, entry)
        gate.loading(base, ::stored) {
            ensureActive()
            val made = originals?.openSnapshot(base).use { original ->
                makeThumbs(nas, entry, large || isCover(entry), original?.data?.toFile(), temp) { !isActive }
            }
            if (made == null) {
                // Zonder datum en grootte zou het merkteken ook voor een latere versie gelden.
                if (canMark(entry)) thumbs.put(none) { it.writeByte(0) }
                noPicture()
            }
            thumbs.put("$base|$SMALL_THUMB") { it.write(made.small) }
            // Het voorproefje is nu overbodig.
            thumbs.remove("$base|$QUICK")
            made.large?.let { bytes -> thumbs.put("$base|$LARGE_THUMB") { it.write(bytes) } }
            fetched(if (large) made.large!! else made.small)
        }
    }

    /** Uit het geheugen, zodat het ook lukt als de cache niet te schrijven is. */
    private fun fetched(bytes: ByteArray): FetchResult = SourceFetchResult(
        ImageSource(Buffer().write(bytes), FileSystem.SYSTEM),
        mimeType = null,
        dataSource = DataSource.NETWORK,
    )

    internal class Factory(
        private val client: () -> NasClient?,
        private val thumbs: () -> DiskCache,
        private val temp: File,
        private val gate: LoadGate,
        private val previews: QuickPreviews,
        private val count: LoadCount,
    ) : Fetcher.Factory<Thumb> {
        override fun create(data: Thumb, options: Options, imageLoader: ImageLoader): Fetcher = ThumbFetcher(
            data.entry, wantsLarge(options.size), client, thumbs(), imageLoader.diskCache, temp, gate, previews, count,
        )
    }
}
