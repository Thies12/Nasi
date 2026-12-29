package nl.nasi.app.data.media

import android.content.Context
import android.graphics.Bitmap
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import coil3.size.Scale
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import okio.Path.Companion.toOkioPath
import java.io.File

private const val MB = 1024L * 1024
private const val ORIGINALS_MAX = 512 * MB
private const val QUICK_LOADS = 6
// Ruim genoeg voor tienduizend en meer kleine miniaturen (10 tot 25 kB per stuk) en de grote erbij.
private const val THUMBS_MIN = 512 * MB
private const val THUMBS_MAX = 2048 * MB

/** Wat er van een miniatuur al op de telefoon staat. */
internal sealed interface Stored {
    class Picture(val bytes: ByteArray) : Stored

    /** Er is zeker geen plaatje. */
    data object None : Stored

    data object Missing : Stored
}

/** De Coil-lader en de twee caches op schijf: miniaturen blijvend, hele foto's als tijdelijk bestand. */
class NasImages(private val context: Context, private val client: () -> NasClient?) {
    private val temp = context.cacheDir.resolve("thumbnail-temp")
    private val oldCache = context.cacheDir.resolve("thumbnails")

    /** Niet in cacheDir: Android ruimt dat zomaar op, en opnieuw maken kost veel lezen van de NAS. */
    private val thumbs: DiskCache by lazy {
        val folder = context.noBackupFilesDir.resolve("thumbs").apply { mkdirs() }
        diskCache(folder, (folder.usableSpace / 10).coerceIn(THUMBS_MIN, THUMBS_MAX))
    }

    private val count = LoadCount()

    /** Waar zolang er een plaatje geladen wordt. */
    internal val isLoading: Boolean get() = count.active

    /**
     * Een Coil-lader die `model = nasEntry` (het origineel), `model = Thumb(nasEntry)` en
     * `model = QuickThumb(nasEntry)` begrijpt.
     */
    val loader: ImageLoader = LoadGate().let { gate ->
        val previews = QuickPreviews({ thumbs }, LoadGate(QUICK_LOADS))
        ImageLoader.Builder(context)
            .components {
                add(NasImageKeyer(client))
                add(ThumbKeyer(client))
                add(QuickThumbKeyer(client))
                add(NasImageFetcher.Factory(client, gate, count))
                add(ThumbFetcher.Factory(client, { thumbs }, temp, gate, previews, count))
                add(QuickThumbFetcher.Factory(client, previews, count))
            }
            .diskCache { diskCache(context.cacheDir.resolve("originals"), ORIGINALS_MAX) }
            .crossfade(true)
            .build()
    }

    private fun baseKey(entry: NasEntry) = cacheKey(client()?.account?.user, entry)

    /** De kleine miniatuur uit de eigen cache; leest nooit van de NAS. Niet op de main thread. */
    internal fun stored(entry: NasEntry): Stored {
        val base = baseKey(entry)
        thumbs.openSnapshot("$base|$NO_PICTURE")?.use { return Stored.None }
        return thumbs.openSnapshot("$base|$SMALL_THUMB")?.use { found ->
            Stored.Picture(thumbs.fileSystem.read(found.data) { readByteArray() })
        } ?: Stored.Missing
    }

    /** Bewaart de kleine miniatuur van [entry], gemaakt van [picture]; dat wordt daarna weggegooid. */
    internal fun storeSmall(entry: NasEntry, picture: Bitmap) {
        val bytes = thumbsOf(picture, false).small
        thumbs.put("${baseKey(entry)}|$SMALL_THUMB") { it.write(bytes) }
    }

    /** Waar als de kleine miniatuur er al is of er zeker geen plaatje is. Niet op de main thread. */
    internal fun isDone(entry: NasEntry): Boolean {
        val base = baseKey(entry)
        return listOf("$base|$SMALL_THUMB", "$base|$NO_PICTURE").any { key ->
            thumbs.openSnapshot(key)?.use { true } ?: false
        }
    }

    /** Laat de miniatuur maken en bewaren, zonder het geheugen van Coil ermee te vullen. */
    internal suspend fun fetch(entry: NasEntry) {
        val request = ImageRequest.Builder(context).data(Thumb(entry)).size(SMALL_THUMB)
            .memoryCachePolicy(CachePolicy.DISABLED)
            .build()
        loader.execute(request)
    }

    /** Zet de scherpe miniatuur in het geheugen, alleen als hij al op de telefoon staat. */
    internal suspend fun prepare(entry: NasEntry, width: Int, height: Int) {
        val longest = if (needsLarge(width, height)) LARGE_THUMB else SMALL_THUMB
        val there = withContext(Dispatchers.IO) {
            thumbs.openSnapshot("${baseKey(entry)}|$longest")?.use { true } ?: false
        }
        if (!there) return
        loader.execute(ImageRequest.Builder(context).data(Thumb(entry)).size(width, height).scale(Scale.FILL).build())
    }

    private fun diskCache(folder: File, max: Long) =
        DiskCache.Builder().directory(folder.toOkioPath()).maxSizeBytes(max).build()

    /** De cache van eerdere versies (met hele foto's) en achtergebleven kladbestanden weg. Niet op de main thread. */
    fun removeLeftovers() {
        oldCache.deleteRecursively()
        temp.deleteRecursively()
    }

    /** Hoeveel er op schijf staat. Niet op de main thread. */
    fun size(): Long = thumbs.size + (loader.diskCache?.size ?: 0)

    fun clear() {
        loader.memoryCache?.clear()
        listOfNotNull(thumbs, loader.diskCache).forEach(::empty)
        temp.deleteRecursively()
    }

    private fun empty(cache: DiskCache) {
        cache.clear()
        // Na een harde stop kunnen er bestanden zijn die niet meer in de administratie staan.
        cache.directory.toFile().listFiles()
            ?.filterNot { it.name.startsWith("journal") }
            ?.forEach { it.delete() }
    }
}
