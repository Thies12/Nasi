package nl.nasi.app.data.media

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever

private const val FIRST_AT_US = 3_000_000L

/** Is het begin zwart, dan op deze delen van de video kijken. */
private val LATER = listOf(0.10, 0.20, 0.35, 0.50)

/** Een pixel telt als licht vanaf deze helderheid (0-255). */
private const val LIGHT_FROM = 40

/** Met minder lichte pixels dan dit deel is een beeld zwart; een losse titel op zwart ook. */
private const val ENOUGH_LIGHT = 0.10

/** Zoveel punten per zijde bekijken is genoeg om zwart te herkennen. */
private const val SAMPLES = 48

/** Welk deel (0-1) van [colors] licht is. */
internal fun lightShare(colors: IntArray): Double {
    if (colors.isEmpty()) return 0.0
    val light = colors.count { color ->
        val red = color shr 16 and 0xFF
        val green = color shr 8 and 0xFF
        val blue = color and 0xFF
        (red * 299 + green * 587 + blue * 114) / 1000 >= LIGHT_FROM
    }
    return light.toDouble() / colors.size
}

/** De momenten om te proberen, in volgorde; zonder bekende duur alleen het begin. */
internal fun frameTimes(durationMs: Long): List<Long> =
    listOf(FIRST_AT_US) + LATER.map { (durationMs * 1000 * it).toLong() }.filter { it > FIRST_AT_US }

/**
 * Het eerste beeld dat niet zwart is, en anders het lichtste. Latere momenten worden alleen gelezen als dat
 * nodig is. Lukt lezen onderweg niet ([readError]), dan komt die fout naar buiten en wordt er niets bewaard.
 */
internal fun <T : Any> firstLight(
    times: List<Long>,
    readError: () -> Throwable?,
    light: (T) -> Double,
    frame: (Long) -> T?,
): T? {
    var best: T? = null
    var most = -1.0
    for (time in times) {
        val found = frame(time)
        readError()?.let { throw it }
        if (found == null) continue
        val share = light(found)
        if (share >= ENOUGH_LIGHT) return found
        if (share > most) {
            best = found
            most = share
        }
    }
    return best
}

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
