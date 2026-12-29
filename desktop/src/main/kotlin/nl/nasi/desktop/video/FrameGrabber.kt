package nl.nasi.desktop.video

import com.sun.jna.Memory
import nl.nasi.app.data.media.firstLight
import nl.nasi.app.data.media.lightShare
import nl.nasi.app.data.media.scaledTo
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.desktop.mpv.MpvEvent
import nl.nasi.desktop.mpv.MpvHandle
import nl.nasi.desktop.mpv.NasStreams
import nl.nasi.desktop.mpv.Renderer
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/** Zoveel video's tegelijk; meer maakt de computer traag. */
private const val AT_ONCE = 2
private const val LOAD_MS = 20_000L
private const val FRAME_MS = 8_000L
private const val SAMPLES = 48

/** Op deze delen van de video kijken tot er een niet-zwart beeld is. */
private val MOMENTS = listOf(10L, 25L, 45L)

private fun later(): Nothing = throw NasException(NasException.Reason.OTHER, "Nu geen videobeeld.")

/** Maakt een beeld uit een video of HEIC-foto met mpv. [busy] is waar zolang er een video speelt. */
class FrameGrabber(private val busy: () -> Boolean) {
    private val turns = Semaphore(AT_ONCE)

    fun grab(client: NasClient, entry: NasEntry, longest: Int): Image? {
        if (busy()) later()
        turns.acquire()
        try {
            if (busy()) later()
            return read(client, entry, longest)
        } finally {
            turns.release()
        }
    }

    private fun read(client: NasClient, entry: NasEntry, longest: Int): Image? {
        val video = entry.kind == FileKind.VIDEO
        val events = LinkedBlockingQueue<MpvEvent>()
        var readError: NasException? = null
        val options = mutableMapOf(
            "vo" to "libmpv", "ao" to "null", "aid" to "no", "sid" to "no", "hwdec" to "no", "pause" to "yes",
            "cache" to "no", "demuxer-max-bytes" to "8MiB", "demuxer-readahead-secs" to "0",
            "image-display-duration" to "inf",
        )
        if (video) options["start"] = "${MOMENTS.first()}%"
        MpvHandle(options, events = { events.add(it) }).use { mpv ->
            NasStreams({ client }) { readError = it }.register(mpv)
            val renderer = Renderer(mpv)
            try {
                mpv.command("loadfile", entry.path.toUriString())
                val loaded = awaitLoad(events)
                readError?.let { throw it }
                if (loaded == null) later()
                // Kapot of onbekend: daar komt nooit een beeld uit.
                if (!loaded) return null
                val times = if (video) MOMENTS else MOMENTS.take(1)
                return firstLight<Image>(times, { readError }, ::share) { moment ->
                    if (moment != times.first()) mpv.command("seek", moment.toString(), "absolute-percent")
                    picture(mpv, renderer, longest)
                }
            } finally {
                renderer.close()
            }
        }
    }

    /** Waar als geladen, onwaar als het niet kan, null als het te lang duurt. */
    private fun awaitLoad(events: LinkedBlockingQueue<MpvEvent>): Boolean? {
        val end = System.currentTimeMillis() + LOAD_MS
        while (System.currentTimeMillis() < end) {
            when (val event = events.poll(200, TimeUnit.MILLISECONDS)) {
                MpvEvent.Loaded -> return true
                is MpvEvent.Ended -> if (event.failed) return false
                else -> if (busy()) later()
            }
        }
        return null
    }

    private fun picture(mpv: MpvHandle, renderer: Renderer, longest: Int): Image? {
        val end = System.currentTimeMillis() + FRAME_MS
        var fresh = false
        while (!fresh && System.currentTimeMillis() < end) fresh = renderer.awaitFrame(100)
        if (!fresh) return null
        val sourceWidth = mpv.get("dwidth")?.toIntOrNull() ?: return null
        val sourceHeight = mpv.get("dheight")?.toIntOrNull() ?: return null
        val (width, height) = scaledTo(sourceWidth, sourceHeight, longest)
        if (width <= 0 || height <= 0) return null
        val row = width * 4
        Memory(row.toLong() * height).use { pixels ->
            if (!renderer.render(pixels, width, height, row)) return null
            val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE)
            val bytes = pixels.getByteArray(0, row * height)
            // mpv laat de vierde byte op nul; bij het verkleinen wordt dat anders doorzichtig.
            for (at in 3 until bytes.size step 4) bytes[at] = -1
            return Image.makeRaster(info, bytes, row)
        }
    }

    private fun share(image: Image): Double {
        val bitmap = org.jetbrains.skia.Bitmap()
        return bitmap.use {
            it.allocPixels(image.imageInfo)
            image.readPixels(it)
            val across = minOf(SAMPLES, image.width)
            val down = minOf(SAMPLES, image.height)
            lightShare(
                IntArray(across * down) { at ->
                    it.getColor(at % across * image.width / across, at / across * image.height / down)
                },
            )
        }
    }
}
