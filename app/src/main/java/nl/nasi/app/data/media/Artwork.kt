package nl.nasi.app.data.media

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import java.io.OutputStream

private const val THUMBNAIL_SIZE = 960
private const val VIDEO_FRAME_AT_US = 3_000_000L

/** Schrijft het plaatje dat bij [entry] hoort naar [output]: de foto zelf, een videobeeld of de hoes. */
internal fun writeArtwork(client: NasClient, entry: NasEntry, output: OutputStream, isCancelled: () -> Boolean) {
    when (entry.kind) {
        FileKind.IMAGE -> client.download(entry.path, output, isCancelled = isCancelled)
        FileKind.VIDEO -> withRetriever(client, entry) { writeFrame(it, output) }
        FileKind.AUDIO -> withRetriever(client, entry) { output.write(it.embeddedPicture ?: noArtwork()) }
        else -> noArtwork()
    }
}

private fun withRetriever(client: NasClient, entry: NasEntry, block: (MediaMetadataRetriever) -> Unit) {
    NasMediaDataSource(client.openRead(entry.path)).use { source ->
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(source)
            block(retriever)
        } finally {
            retriever.release()
        }
    }
}

private fun writeFrame(retriever: MediaMetadataRetriever, output: OutputStream) {
    val frame = retriever.getScaledFrameAtTime(
        VIDEO_FRAME_AT_US,
        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
        THUMBNAIL_SIZE,
        THUMBNAIL_SIZE,
    ) ?: noArtwork()
    frame.compress(Bitmap.CompressFormat.JPEG, 85, output)
    frame.recycle()
}

private fun noArtwork(): Nothing = throw NasException(NasException.Reason.OTHER, "Geen afbeelding.")
