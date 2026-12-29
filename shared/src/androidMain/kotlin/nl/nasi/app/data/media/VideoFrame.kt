package nl.nasi.app.data.media

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever

/** Zoveel punten per zijde bekijken is genoeg om zwart te herkennen. */
private const val SAMPLES = 48

internal fun frameOf(retriever: MediaMetadataRetriever, longest: Int, readError: () -> Throwable?): Bitmap? {
    val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    val frame = firstLight(frameTimes(duration), readError, { lightShare(sampled(it)) }) { time ->
        retriever.getScaledFrameAtTime(time, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, longest, longest)
    }
    if (frame != null) return frame
    // Zonder videospoor komt er nooit een beeld; anders kan het aan de telefoon liggen en proberen we het later.
    if (retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == null) return null
    throw IllegalStateException("Nu geen videobeeld.")
}

private fun sampled(bitmap: Bitmap): IntArray {
    val across = minOf(SAMPLES, bitmap.width)
    val down = minOf(SAMPLES, bitmap.height)
    return IntArray(across * down) { at ->
        bitmap.getPixel(at % across * bitmap.width / across, at / across * bitmap.height / down)
    }
}
