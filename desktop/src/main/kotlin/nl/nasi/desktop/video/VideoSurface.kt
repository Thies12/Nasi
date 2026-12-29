package nl.nasi.desktop.video

import com.sun.jna.Pointer
import nl.nasi.desktop.mpv.MpvHandle
import nl.nasi.desktop.mpv.Renderer
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.math.roundToInt

/** Niet groter tekenen dan dit; daarboven schaalt de videokaart het. */
private const val MOST_WIDTH = 1920
private const val MOST_HEIGHT = 1080
private const val LEAST_HEIGHT = 720

/**
 * De maat om op te tekenen: in de verhouding van de video, passend in het vlak. Een kleine video wordt tot
 * 720p vergroot, zodat de ondertitels scherp blijven.
 */
fun renderSize(videoWidth: Int, videoHeight: Int, width: Int, height: Int): Pair<Int, Int> {
    if (videoWidth <= 0 || videoHeight <= 0 || width <= 0 || height <= 0) return 0 to 0
    val scale = minOf(
        width.toDouble() / videoWidth,
        height.toDouble() / videoHeight,
        MOST_WIDTH.toDouble() / videoWidth,
        MOST_HEIGHT.toDouble() / videoHeight,
        maxOf(1.0, LEAST_HEIGHT.toDouble() / videoHeight),
    )
    return (videoWidth * scale).roundToInt().coerceAtLeast(2) to (videoHeight * scale).roundToInt().coerceAtLeast(2)
}

/** Haalt de beelden van mpv op een eigen thread en houdt het laatste klaar om te tekenen. */
class VideoSurface(mpv: MpvHandle, private val drawn: () -> Unit) : AutoCloseable {
    private val renderer = Renderer(mpv)
    @Volatile private var running = true
    @Volatile private var surface = 0 to 0
    @Volatile private var video = 0 to 0
    @Volatile private var redraw = false

    private val lock = Any()
    private var image: Image? = null
    private var bitmap: Bitmap? = null

    /** Hoe lang het tekenen van een beeld gemiddeld duurde, voor de controle of 1080p soepel blijft. */
    @Volatile var renderMillis = 0.0
        private set

    private val thread = Thread(::loop, "nasi-beeld").apply { isDaemon = true; start() }

    fun resize(width: Int, height: Int) {
        surface = width to height
        redraw = true
    }

    fun videoSize(width: Int, height: Int) {
        video = width to height
        redraw = true
    }

    /** Geeft het laatste beeld aan [draw]; het blijft zolang geldig. */
    fun withImage(draw: (Image) -> Unit) = synchronized(lock) { image?.let(draw) }

    private fun loop() {
        while (running) {
            val fresh = renderer.awaitFrame(100)
            if (!running) break
            if (!fresh && !redraw) continue
            redraw = false
            val (width, height) = renderSize(video.first, video.second, surface.first, surface.second)
            if (width > 0 && height > 0) frame(width, height)
        }
    }

    private fun frame(width: Int, height: Int) {
        var target = bitmap
        if (target == null || target.width != width || target.height != height) {
            target?.close()
            target = Bitmap().apply {
                allocPixels(ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.OPAQUE))
            }
            bitmap = target
        }
        val pixels = target.peekPixels() ?: return
        val started = System.nanoTime()
        // mpv schrijft rechtstreeks in het geheugen van de bitmap.
        if (!renderer.render(Pointer(pixels.addr), width, height, pixels.rowBytes)) return
        target.notifyPixelsChanged()
        val made = Image.makeFromBitmap(target)
        synchronized(lock) {
            image?.close()
            image = made
        }
        renderMillis = renderMillis * 0.95 + (System.nanoTime() - started) / 1e6 * 0.05
        drawn()
    }

    /** Voor de [MpvHandle] dichtgaat. */
    override fun close() {
        running = false
        thread.join(3_000)
        synchronized(lock) {
            image?.close()
            image = null
        }
        bitmap?.close()
        renderer.close()
    }
}
