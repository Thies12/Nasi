package nl.nasi.app.data.media

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import nl.nasi.app.data.nas.NasEntry

/** Langste zijde van een voorproefje. */
private const val PREVIEW_SIDE = 64
private const val BUDGET = 24L * 1024 * 1024

/** Ruwweg wat een voorproefje kost. */
private const val EACH = 8 * 1024
private const val DISK_WORKERS = 4
private const val WAIT_MS = 5_000L

/**
 * De plekken op volgorde van afstand tot [center]: eerst zelf, dan om en om erna en ervoor.
 * Met [loops] loopt het rek rond.
 */
internal fun warmOrder(center: Int, count: Int, loops: Boolean): Sequence<Int> = sequence {
    if (count <= 0) return@sequence
    val start = if (loops) center.mod(count) else center.coerceIn(0, count - 1)
    yield(start)
    for (step in 1..if (loops) count / 2 else count - 1) {
        val after = start + step
        val before = start - step
        if (loops) {
            yield(after.mod(count))
            // Precies aan de overkant is het hetzelfde doosje.
            if (before.mod(count) != after.mod(count)) yield(before.mod(count))
        } else {
            if (after < count) yield(after)
            if (before >= 0) yield(before)
        }
    }
}

/** Bewaart tot [max] bytes; wat het langst niet gebruikt is valt eraf. Niet voor meerdere threads tegelijk. */
internal class SizedLru<K : Any, V : Any>(private val max: Long, private val sizeOf: (V) -> Int) {
    private val values = LinkedHashMap<K, V>(16, 0.75f, true)
    var size = 0L
        private set

    operator fun get(key: K): V? = values[key]

    /** Geeft terug wat eraf gevallen is. */
    fun put(key: K, value: V): List<K> {
        values.put(key, value)?.let { size -= sizeOf(it) }
        size += sizeOf(value)
        val dropped = ArrayList<K>()
        val oldest = values.entries.iterator()
        while (size > max && oldest.hasNext()) {
            val entry = oldest.next()
            size -= sizeOf(entry.value)
            dropped.add(entry.key)
            oldest.remove()
        }
        return dropped
    }

    fun clear() {
        values.clear()
        size = 0
    }
}

/**
 * Piepkleine voorproefjes van alle hoezen in het geheugen, zodat een doosje bij snel bladeren niet leeg is.
 * Van de NAS wordt er hooguit een tegelijk gelezen, en alleen als [mayReadNas] dat toelaat.
 */
class CoverPreviews(private val images: NasImages, private val mayReadNas: () -> Boolean) {
    private val lock = Any()
    private val shown = HashMap<NasEntry, MutableState<ImageBitmap?>>()
    private val kept = SizedLru<NasEntry, ImageBitmap>(BUDGET) { it.width * it.height * 2 }

    /** Hiervan is er zeker geen plaatje. */
    private val none = HashSet<NasEntry>()
    private var round = 0
    private val nasLane = Mutex()

    /** Het voorproefje van [cover]; verandert als het binnenkomt. */
    fun preview(cover: NasEntry): State<ImageBitmap?> = synchronized(lock) {
        // Alleen hier gemaakt (tijdens het opbouwen van het scherm), de achtergrond vult hem alleen.
        shown.getOrPut(cover) { mutableStateOf(kept[cover]) }
    }

    /** Vult de voorproefjes vanaf [center] naar buiten; stoppen mag altijd, later gaat het verder. */
    suspend fun warm(covers: List<NasEntry?>, center: Int, loops: Boolean): Unit = withContext(Dispatchers.IO) {
        val started = synchronized(lock) { round }
        val order = warmOrder(center, covers.size, loops)
            .take((BUDGET / EACH).toInt())
            .mapNotNull { covers[it] }
            .iterator()
        val missing = Channel<NasEntry>(Channel.UNLIMITED)
        coroutineScope {
            launch { fromNas(missing, started) }
            List(DISK_WORKERS) {
                launch {
                    while (true) {
                        ensureActive()
                        val cover = synchronized(order) { if (order.hasNext()) order.next() else null } ?: break
                        if (!known(cover) && !fromDisk(cover, started)) missing.send(cover)
                    }
                }
            }.joinAll()
            missing.close()
        }
    }

    /** Zet de scherpe hoes alvast klaar, als die al op de telefoon staat. */
    suspend fun sharpen(cover: NasEntry, width: Int, height: Int) = images.prepare(cover, width, height)

    fun clear() = synchronized(lock) {
        round++
        shown.values.forEach { it.value = null }
        shown.clear()
        kept.clear()
        none.clear()
    }

    private fun known(cover: NasEntry): Boolean = synchronized(lock) { cover in none || kept[cover] != null }

    private suspend fun fromNas(missing: Channel<NasEntry>, started: Int) {
        for (cover in missing) {
            nasLane.withLock {
                while (!mayReadNas()) delay(WAIT_MS)
                if (!fromDisk(cover, started)) {
                    images.fetch(cover)
                    // Mislukt (verbinding weg bijvoorbeeld): even rust, niet de hele lijst achter elkaar.
                    if (!fromDisk(cover, started)) delay(WAIT_MS)
                }
            }
        }
    }

    /** Waar als er niets meer te halen valt: voorproefje gemaakt, of zeker geen plaatje. */
    private fun fromDisk(cover: NasEntry, started: Int): Boolean {
        val stored = runCatching { images.stored(cover) }.getOrDefault(Stored.Missing)
        return when (stored) {
            Stored.Missing -> false
            Stored.None -> {
                keep(cover, null, started)
                true
            }
            is Stored.Picture -> {
                keep(cover, previewOf(stored.bytes), started)
                true
            }
        }
    }

    private fun keep(cover: NasEntry, picture: ImageBitmap?, started: Int) = synchronized(lock) {
        // Intussen gewist (uitgelogd): niets meer bewaren.
        if (started != round) return@synchronized
        if (picture == null) {
            none.add(cover)
        } else {
            kept.put(cover, picture).forEach { shown[it]?.value = null }
            shown[cover]?.value = picture
        }
    }
}

private fun previewOf(bytes: ByteArray): ImageBitmap? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    var sample = 1
    while (maxOf(options.outWidth, options.outHeight) / (sample * 2) >= PREVIEW_SIDE) sample *= 2
    options.inJustDecodeBounds = false
    options.inSampleSize = sample
    options.inPreferredConfig = Bitmap.Config.RGB_565
    val read = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    val (width, height) = scaledSize(read.width, read.height, PREVIEW_SIDE)
    val small = Bitmap.createScaledBitmap(read, width, height, true)
    // Met doorzichtigheid komt er toch een groter formaat uit.
    val lean = if (small.config == Bitmap.Config.RGB_565) small else small.copy(Bitmap.Config.RGB_565, false)
    return lean.asImageBitmap()
}
