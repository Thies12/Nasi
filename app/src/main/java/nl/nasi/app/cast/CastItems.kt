package nl.nasi.app.cast

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import nl.nasi.app.data.media.NasMediaDataSource
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import java.io.ByteArrayOutputStream

private const val TAG_BUDGET_MS = 4_000L
private const val MAX_PHOTO_BYTES = 80L * 1024 * 1024

/** Maakt wat de tv te horen krijgt. In de adressen staat alleen een willekeurige code. */
class CastItems(private val client: NasClient, private val server: CastServer) {

    fun video(path: NasPath, mimeType: String): MediaItem =
        item(server.add(NasContent(client, path, mimeType)), mimeType, path.name.substringBeforeLast('.'))

    /** Titel en artiest uit het bestand, zolang dat niet te lang duurt; anders de bestandsnaam. */
    fun songs(entries: List<NasEntry>, start: Int): List<MediaItem> {
        val deadline = System.currentTimeMillis() + TAG_BUDGET_MS
        val tags = HashMap<Int, Pair<String?, String?>>()
        for (index in entries.indices.sortedBy { kotlin.math.abs(it - start) }) {
            if (System.currentTimeMillis() > deadline) break
            tags[index] = readTags(entries[index].path)
        }
        return entries.mapIndexed { index, entry ->
            val mimeType = castMimeType(entry.name) ?: "audio/mpeg"
            val (title, artist) = tags[index] ?: (null to null)
            item(
                server.add(NasContent(client, entry.path, mimeType)),
                mimeType,
                title ?: entry.name.substringBeforeLast('.'),
                artist,
                server.add(BytesContent("image/jpeg") { cover(entry.path) }).toUri(),
            )
        }
    }

    fun photo(entry: NasEntry): MediaItem {
        val url = server.add(BytesContent("image/jpeg") { photoBytes(entry) })
        return item(url, "image/jpeg", entry.name.substringBeforeLast('.'), artwork = url.toUri())
    }

    private fun item(url: String, mimeType: String, title: String, artist: String? = null, artwork: Uri? = null) =
        MediaItem.Builder()
            .setUri(url)
            .setMimeType(mimeType)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setArtworkUri(artwork).build())
            .build()

    private fun photoBytes(entry: NasEntry): ByteArray {
        if (entry.size > MAX_PHOTO_BYTES) throw NasException(NasException.Reason.OTHER, "Deze foto is te groot.")
        val original = ByteArrayOutputStream().also { client.download(entry.path, it) }
        return scaledJpeg(original.toByteArray())
    }

    private fun cover(path: NasPath): ByteArray =
        withRetriever(path) { it.embeddedPicture }?.let(::scaledJpeg)
            ?: throw NasException(NasException.Reason.NOT_FOUND)

    private fun readTags(path: NasPath): Pair<String?, String?> = runCatching {
        withRetriever(path) {
            it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) to
                it.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
        }
    }.getOrDefault(null to null)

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
