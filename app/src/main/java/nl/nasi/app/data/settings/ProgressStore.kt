package nl.nasi.app.data.settings

import java.util.concurrent.Executors
import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

@Serializable
data class VideoPosition(val positionMs: Long, val durationMs: Long)

/** Waar video's gebleven zijn (sleutel: NasPath.toUriString()) en wat onlangs geopend is. */
@Serializable
data class Progress(
    val positions: Map<String, VideoPosition> = emptyMap(),
    val recent: List<NasEntry> = emptyList(),
    /** Uitgekeken video's, de laatste achteraan. */
    val finished: List<String> = emptyList(),
)

class ProgressStore(context: Context) {
    private val prefs = context.getSharedPreferences("progress", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val current = MutableStateFlow(load())

    val state: StateFlow<Progress> = current.asStateFlow()
    private val writer = Executors.newSingleThreadExecutor()

    fun position(path: NasPath): Long = current.value.positions[path.toUriString()]?.positionMs ?: 0L

    /** Een bijna uitgekeken video begint de volgende keer weer vooraan. */
    @Synchronized
    fun savePosition(path: NasPath, positionMs: Long, durationMs: Long) {
        val key = path.toUriString()
        val positions = LinkedHashMap(current.value.positions)
        positions.remove(key)
        val finished = durationMs > 0 && positionMs >= durationMs * 95 / 100
        if (positionMs > 0 && !finished) positions[key] = VideoPosition(positionMs, durationMs)
        while (positions.size > MAX_POSITIONS) positions.remove(positions.keys.first())
        var done = current.value.finished
        if (finished) done = (done - key + key).takeLast(MAX_FINISHED)
        store(current.value.copy(positions = positions, finished = done))
    }

    @Synchronized
    fun addRecent(entry: NasEntry) {
        val others = current.value.recent.filter { it.path != entry.path }
        store(current.value.copy(recent = (listOf(entry) + others).take(MAX_RECENT)))
    }

    @Synchronized
    fun clear() {
        current.value = Progress()
        // Na de eventueel nog wachtende schrijfacties.
        writer.submit { prefs.edit(commit = true) { clear() } }.get()
    }

    private fun load(): Progress = runCatching {
        json.decodeFromString<Progress>(prefs.getString(KEY, null)!!)
    }.getOrDefault(Progress())

    private fun store(progress: Progress) {
        current.value = progress
        // JSON maken niet op de main thread; altijd de nieuwste stand.
        writer.execute { prefs.edit { putString(KEY, json.encodeToString(Progress.serializer(), current.value)) } }
    }

    private companion object {
        const val KEY = "progress"
        const val MAX_RECENT = 60
        const val MAX_FINISHED = 500
        const val MAX_POSITIONS = 200
    }
}
