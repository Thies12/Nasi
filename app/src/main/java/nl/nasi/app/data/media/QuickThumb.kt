package nl.nasi.app.data.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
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
import kotlinx.coroutines.withContext
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import okio.Buffer
import okio.FileSystem

/** Vraag om een snel voorproefje van een foto: wat al bewaard is, anders uit het begin van het bestand. */
data class QuickThumb(val entry: NasEntry)

/** Het voorproefje van een foto; [bytes] is null als er zeker geen is. */
internal class Quick(val bytes: ByteArray?, val from: DataSource)

/** Het voorproefje als plaatje; [width] en [height] zijn de maten van de miniatuur voor het bijsnijden. */
private class Embedded(val picture: Bitmap, val width: Int, val height: Int)

/** De ingebakken miniatuur, bijgesneden en rechtop gezet. */
private fun pictureOf(preview: ExifPreview): Embedded? {
    val read = BitmapFactory.decodeByteArray(preview.jpeg, 0, preview.jpeg.size) ?: return null
    val crop = cropFor(read.width, read.height, preview.width, preview.height)
    val turn = turnFor(preview.orientation)
    val matrix = Matrix().apply {
        postRotate(turn.degrees.toFloat())
        if (turn.mirrored) postScale(-1f, 1f)
    }
    val width = read.width
    val height = read.height
    val result = Bitmap.createBitmap(read, crop.x, crop.y, crop.width, crop.height, matrix, true)
    if (result !== read) read.recycle()
    return Embedded(result, width, height)
}

/**
 * Haalt voorproefjes uit het begin van foto's en bewaart ze. Heeft een eigen [gate], zodat ze nooit op hele
 * downloads wachten.
 */
internal class QuickPreviews(private val thumbs: () -> DiskCache, private val gate: LoadGate) {

    suspend fun load(nas: NasClient, entry: NasEntry): Quick {
        val base = cacheKey(nas.account.user, entry)
        return gate.loading(base, { known(base, entry) }) {
            withContext(Dispatchers.IO) {
                ensureActive()
                made(nas, entry, base)
            }
        }
    }

    /** Wat zonder lezen van de NAS al bekend is. */
    private fun known(base: String, entry: NasEntry): Quick? {
        val cache = thumbs()
        fun bytes(key: String) = cache.openSnapshot("$base|$key")?.use { found ->
            cache.fileSystem.read(found.data) { readByteArray() }
        }
        return when (quickSource(entry) { cache.openSnapshot("$base|$it")?.use { true } ?: false }) {
            QuickSource.NONE -> Quick(null, DataSource.DISK)
            QuickSource.SMALL -> bytes("$SMALL_THUMB")?.let { Quick(it, DataSource.DISK) }
            QuickSource.QUICK_STORED -> bytes(QUICK)?.let { Quick(it, DataSource.DISK) }
            QuickSource.READ -> null
        }
    }

    /** Een leesfout komt naar buiten: dan weten we niets en komt er geen merkteken. */
    private fun made(nas: NasClient, entry: NasEntry, base: String): Quick {
        val preview = exifPreview(nas.readStart(entry.path, PREVIEW_BYTES))
        val found = preview?.let(::pictureOf)
        if (found == null) {
            // Zonder datum en grootte zou het merkteken ook voor een latere versie gelden.
            if (canMark(entry)) thumbs().put("$base|$NO_QUICK") { it.writeByte(0) }
            return Quick(null, DataSource.NETWORK)
        }
        val sharp = replacesSmall(entry, found.width, found.height, preview.width, preview.height)
        val key = if (sharp) "$SMALL_THUMB" else QUICK
        val bytes = thumbsOf(found.picture, false).small
        thumbs().put("$base|$key") { it.write(bytes) }
        return Quick(bytes, DataSource.NETWORK)
    }
}

class QuickThumbKeyer(private val client: () -> NasClient?) : Keyer<QuickThumb> {
    override fun key(data: QuickThumb, options: Options): String =
        cacheKey(client()?.account?.user, data.entry) + "|" + QUICK
}

class QuickThumbFetcher private constructor(
    private val entry: NasEntry,
    private val client: () -> NasClient?,
    private val previews: QuickPreviews,
    private val count: LoadCount,
) : Fetcher {

    override suspend fun fetch(): FetchResult = count.counting {
        withContext(Dispatchers.IO) {
            val quick = previews.load(loggedIn(client()), entry)
            val bytes = quick.bytes ?: noPicture()
            SourceFetchResult(
                ImageSource(Buffer().write(bytes), FileSystem.SYSTEM),
                mimeType = null,
                dataSource = quick.from,
            )
        }
    }

    internal class Factory(
        private val client: () -> NasClient?,
        private val previews: QuickPreviews,
        private val count: LoadCount,
    ) : Fetcher.Factory<QuickThumb> {
        override fun create(data: QuickThumb, options: Options, imageLoader: ImageLoader): Fetcher =
            QuickThumbFetcher(data.entry, client, previews, count)
    }
}
