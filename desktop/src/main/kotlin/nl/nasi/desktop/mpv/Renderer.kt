package nl.nasi.desktop.mpv

import com.sun.jna.Memory
import com.sun.jna.Pointer
import com.sun.jna.ptr.PointerByReference
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

private const val PARAM_API_TYPE = 1
private const val PARAM_SW_SIZE = 17
private const val PARAM_SW_FORMAT = 18
private const val PARAM_SW_STRIDE = 19
private const val PARAM_SW_POINTER = 20
private const val UPDATE_FRAME = 1L

/**
 * mpv tekent elk beeld (met ondertitels) in ons eigen geheugen, zodat Compose het als gewoon plaatje toont en de
 * knoppen er niet bij flikkeren. Alle functies horen op dezelfde thread. Vrijgeven voor de [MpvHandle] sluit.
 */
class Renderer(mpv: MpvHandle) : AutoCloseable {
    private val api = checkNotNull(Mpv.api)
    private val arrived = Semaphore(0)
    private val update = UpdateCallback { arrived.release() }
    private val context: Pointer

    // Een keer gemaakt; bij elk beeld alleen opnieuw gevuld.
    private val size = Memory(8)
    private val format = nativeText("bgr0")
    private val stride = Memory(8)
    private val params = Memory(16L * 5)

    init {
        val create = Memory(32)
        create.clear()
        val type = nativeText("sw")
        param(create, 0, PARAM_API_TYPE, type)
        val result = PointerByReference()
        check(api.mpv_render_context_create(result, mpv.pointer, create) >= 0) { "Beeld tekenen lukt niet" }
        context = result.value
        api.mpv_render_context_set_update_callback(context, update, null)
    }

    private fun param(array: Memory, index: Int, type: Int, data: Pointer) {
        array.setInt(16L * index, type)
        array.setPointer(16L * index + 8, data)
    }

    /** Wacht hooguit [millis] op een nieuw beeld. */
    fun awaitFrame(millis: Long): Boolean {
        arrived.tryAcquire(millis, TimeUnit.MILLISECONDS)
        arrived.drainPermits()
        return api.mpv_render_context_update(context) and UPDATE_FRAME != 0L
    }

    /** Tekent het huidige beeld als BGRA in [pixels], [rowBytes] per regel. */
    fun render(pixels: Pointer, width: Int, height: Int, rowBytes: Int): Boolean {
        size.setInt(0, width)
        size.setInt(4, height)
        stride.setLong(0, rowBytes.toLong())
        params.clear()
        param(params, 0, PARAM_SW_SIZE, size)
        param(params, 1, PARAM_SW_FORMAT, format)
        param(params, 2, PARAM_SW_STRIDE, stride)
        param(params, 3, PARAM_SW_POINTER, pixels)
        return api.mpv_render_context_render(context, params) >= 0
    }

    override fun close() {
        api.mpv_render_context_set_update_callback(context, null, null)
        api.mpv_render_context_free(context)
    }
}
