package nl.nasi.app.ui.document

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

private const val CACHE_BYTES = 48 * 1024 * 1024
private const val MAX_HEIGHT = 4096

/** De pagina's van een pdf. [PdfRenderer] kan maar een pagina tegelijk, vandaar de [Mutex]. */
class PdfPages private constructor(private val renderer: PdfRenderer, firstRatio: Float) {
    private val mutex = Mutex()
    private var closed = false
    private val cache = object : LruCache<Pair<Int, Int>, Bitmap>(CACHE_BYTES) {
        override fun sizeOf(key: Pair<Int, Int>, value: Bitmap) = value.byteCount
    }

    val count: Int = renderer.pageCount

    /** Breedte gedeeld door hoogte van de eerste pagina, voor de lege plek. */
    val ratio: Float = firstRatio

    /** De pagina op [width] beeldpunten breed, of null als hij niet te tekenen is. */
    suspend fun render(page: Int, width: Int): Bitmap? {
        cache.get(page to width)?.let { return it }
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                if (closed) null else cache.get(page to width) ?: draw(page, width)?.also { cache.put(page to width, it) }
            }
        }
    }

    private fun draw(number: Int, width: Int): Bitmap? = try {
        renderer.openPage(number).use { page ->
            val height = (width.toLong() * page.height / page.width.coerceAtLeast(1)).toInt().coerceIn(1, MAX_HEIGHT)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    } catch (_: RuntimeException) {
        null
    } catch (_: OutOfMemoryError) {
        cache.evictAll()
        null
    }

    fun close() {
        CoroutineScope(Dispatchers.IO).launch {
            mutex.withLock {
                if (!closed) {
                    closed = true
                    renderer.close()
                }
            }
        }
    }

    companion object {
        /** Gooit SecurityException bij een wachtwoord en IOException bij een kapot bestand. */
        fun open(file: File): PdfPages {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            var renderer: PdfRenderer? = null
            try {
                val opened = PdfRenderer(descriptor)
                renderer = opened
                val ratio = opened.openPage(0).use { it.width.toFloat() / it.height.coerceAtLeast(1) }
                return PdfPages(opened, ratio.coerceIn(0.1f, 10f))
            } catch (error: Throwable) {
                // De renderer sluit zelf de descriptor.
                if (renderer != null) renderer.close() else descriptor.close()
                throw error
            }
        }
    }
}
