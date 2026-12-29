package nl.nasi.app.data.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.library.choosing
import nl.nasi.app.data.nas.NasPath

/**
 * Per map (of los bestand) de keuze "films" of "eigen video's". Staat alleen op de telefoon, op share en pad, zodat hij bij elk
 * adres van de NAS geldt.
 */
class KindStore(context: Context) {
    private val prefs = context.getSharedPreferences("kinds", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(load())
    val choices: StateFlow<Map<NasPath, VideoKind>> = current.asStateFlow()

    /** Geeft de vorige keuze van deze map terug, om ongedaan te kunnen maken; null haalt de keuze weg. */
    @Synchronized
    fun choose(folder: NasPath, kind: VideoKind?): VideoKind? {
        val previous = current.value[folder]
        current.value = current.value.choosing(folder, kind)
        prefs.edit {
            if (kind == null) remove(folder.toUriString()) else putString(folder.toUriString(), kind.name)
        }
        return previous
    }

    @Synchronized
    fun clear() {
        current.value = emptyMap()
        prefs.edit { clear() }
    }

    private fun load(): Map<NasPath, VideoKind> = prefs.all.entries.mapNotNull { (key, value) ->
        val kind = VideoKind.entries.firstOrNull { it.name == value } ?: return@mapNotNull null
        runCatching { NasPath.parse(key) to kind }.getOrNull()
    }.toMap()
}
