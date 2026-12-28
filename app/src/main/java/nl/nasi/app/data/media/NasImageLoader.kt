package nl.nasi.app.data.media

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.request.crossfade
import nl.nasi.app.data.nas.NasClient
import okio.Path.Companion.toOkioPath
import java.io.File

private const val MB = 1024L * 1024
private const val ORIGINALS_MAX = 512 * MB
private const val THUMBS_MIN = 256 * MB
private const val THUMBS_MAX = 2048 * MB

/** De Coil-lader en de twee caches op schijf: miniaturen blijvend, hele foto's als tijdelijk bestand. */
class NasImages(context: Context, client: () -> NasClient?) {
    private val temp = context.cacheDir.resolve("thumbnail-temp")
    private val oldCache = context.cacheDir.resolve("thumbnails")

    /** Niet in cacheDir: Android ruimt dat zomaar op, en opnieuw maken kost veel lezen van de NAS. */
    private val thumbs: DiskCache by lazy {
        val folder = context.noBackupFilesDir.resolve("thumbs").apply { mkdirs() }
        diskCache(folder, (folder.usableSpace / 10).coerceIn(THUMBS_MIN, THUMBS_MAX))
    }

    /** Een Coil-lader die `model = nasEntry` (het origineel) en `model = Thumb(nasEntry)` begrijpt. */
    val loader: ImageLoader = LoadGate().let { gate ->
        ImageLoader.Builder(context)
            .components {
                add(NasImageKeyer(client))
                add(ThumbKeyer(client))
                add(NasImageFetcher.Factory(client, gate))
                add(ThumbFetcher.Factory(client, { thumbs }, temp, gate))
            }
            .diskCache { diskCache(context.cacheDir.resolve("originals"), ORIGINALS_MAX) }
            .crossfade(true)
            .build()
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
