package nl.nasi.app.cast

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Typeface
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.library.trackOf
import nl.nasi.app.data.media.NasMediaDataSource
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.tintFor
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/** Waar de letters van de gedeelde module in de app staan. */
private const val FONTS = "composeResources/nl.nasi.app.res/font"

private const val TAG_BUDGET_MS = 4_000L
private const val MAX_PHOTO_BYTES = 80L * 1024 * 1024
private const val ART_COVER = 900

private data class Tags(val title: String? = null, val artist: String? = null, val album: String? = null, val durationMs: Long? = null)

private fun tintOf(path: NasPath): Tint = tintFor(path.parent ?: path)

/** Maakt wat de tv te horen krijgt. In de adressen staat alleen een willekeurige code. */
class CastItems(
    private val app: Context,
    private val client: NasClient,
    private val server: CastServer,
    /** Nasi TV tekent zelf het doosje: dan de kale hoes, en wat al bekend is hoeft niet gelezen. */
    private val rawCovers: Boolean = false,
    /** Sonos wil een echte extensie achter elk adres. */
    private val extensions: Boolean = false,
    private val known: (NasEntry) -> TrackTags? = { null },
) {

    fun video(path: NasPath, mimeType: String): MediaItem = item(
        server.add(NasContent(client, path, mimeType)),
        mimeType,
        path.name.substringBeforeLast('.'),
    )

    /** Titel en artiest uit het bestand, zolang dat niet te lang duurt; anders de bestandsnaam. */
    fun songs(entries: List<NasEntry>, start: Int): List<MediaItem> {
        val deadline = System.currentTimeMillis() + TAG_BUDGET_MS
        val tags = HashMap<Int, Tags>()
        entries.forEachIndexed { index, entry ->
            known(entry)?.let { tags[index] = Tags(it.title, it.artist ?: it.albumArtist, it.album, it.durationMs) }
        }
        for (index in entries.indices.sortedBy { kotlin.math.abs(it - start) }) {
            if (index in tags) continue
            if (System.currentTimeMillis() > deadline) break
            tags[index] = readTags(entries[index].path)
        }
        return entries.mapIndexed { index, entry -> song(entry, tags[index] ?: Tags()) }
    }

    /** De duur uit het bestand zelf; 0 als die niet te lezen is. */
    fun length(entry: NasEntry): Long = readTags(entry.path).durationMs ?: 0

    private fun song(entry: NasEntry, tags: Tags): MediaItem {
        val mimeType = castMimeType(entry.name) ?: "audio/mpeg"
        val album = tags.album ?: trackOf(entry, null).album
        return item(
            add(NasContent(client, entry.path, mimeType), entry.name.substringAfterLast('.').lowercase()),
            mimeType,
            tags.title ?: entry.name.substringBeforeLast('.'),
            tags.artist,
            add(cover(entry), "jpg").toUri(),
            album,
            tags.durationMs,
        )
    }

    private fun add(content: CastContent, extension: String) = server.add(content, extension.takeIf { extensions })

    private fun cover(entry: NasEntry): CastContent =
        if (rawCovers) FreshContent("image/jpeg") { checkNotNull(withRetriever(entry.path) { it.embeddedPicture }) }
        else BytesContent("image/jpeg") { art(entry) }

    fun photo(entry: NasEntry): MediaItem {
        val url = server.add(BytesContent("image/jpeg") { photoBytes(entry) })
        return item(url, "image/jpeg", entry.name.substringBeforeLast('.'), artwork = url.toUri())
    }

    private fun item(
        url: String,
        mimeType: String,
        title: String,
        artist: String? = null,
        artwork: Uri? = null,
        album: String? = null,
        durationMs: Long? = null,
    ) = MediaItem.Builder()
        .setUri(url)
        .setMimeType(mimeType)
        .setMediaMetadata(
            MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).setArtworkUri(artwork)
                .setDurationMs(durationMs?.takeIf { it > 0 }).build(),
        )
        .build()

    private fun photoBytes(entry: NasEntry): ByteArray {
        if (entry.size > MAX_PHOTO_BYTES) throw NasException(NasException.Reason.OTHER, "Deze foto is te groot.")
        val original = ByteArrayOutputStream().also { client.download(entry.path, it) }
        return scaledJpeg(original.toByteArray())
    }

    /** Het cd-beeld; zonder hoes staan artiest en album op het doosje. */
    private fun art(entry: NasEntry): ByteArray {
        val (picture, tags) = runCatching {
            withRetriever(entry.path) { it.embeddedPicture to tagsOf(it) }
        }.getOrDefault(null to Tags())
        val track = trackOf(entry, null)
        val title = tags.title ?: track.title
        val text = CaseText(
            tags.artist ?: track.artist ?: title,
            tags.album ?: track.album ?: title,
            Typeface.create(Typeface.createFromAsset(app.assets, "$FONTS/fraunces.ttf"), Typeface.BOLD),
            Typeface.createFromAsset(app.assets, "$FONTS/dm_sans.ttf"),
        )
        val cover = picture?.let { runCatching { decodeCover(it) }.getOrNull() }
        return try {
            tvArtJpeg(tintOf(entry.path), cover, text)
        } finally {
            cover?.recycle()
        }
    }

    private fun decodeCover(data: ByteArray): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(ByteBuffer.wrap(data))) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = minOf(1f, ART_COVER / minOf(info.size.width, info.size.height).toFloat())
            decoder.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1),
            )
        }

    private fun tagsOf(retriever: MediaMetadataRetriever): Tags {
        fun read(key: Int) = retriever.extractMetadata(key)?.trim()?.takeIf { it.isNotEmpty() }
        return Tags(
            read(MediaMetadataRetriever.METADATA_KEY_TITLE),
            read(MediaMetadataRetriever.METADATA_KEY_ARTIST),
            read(MediaMetadataRetriever.METADATA_KEY_ALBUM),
            read(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
        )
    }

    private fun readTags(path: NasPath): Tags = runCatching { withRetriever(path, ::tagsOf) }.getOrDefault(Tags())

    private fun <T> withRetriever(path: NasPath, block: (MediaMetadataRetriever) -> T): T =
        NasMediaDataSource(client.openRead(path)).use { source ->
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(source)
                block(retriever)
            } finally {
                retriever.release()
            }
        }
}
