package nl.nasi.app.data.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SortOrder { NAME, DATE, SIZE }

data class FolderView(val grid: Boolean = true, val sort: SortOrder = SortOrder.NAME)

/** Hoe mappen getoond worden. */
class UiPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(
        FolderView(
            grid = prefs.getBoolean("grid", true),
            sort = SortOrder.entries.getOrElse(prefs.getInt("sort", 0)) { SortOrder.NAME },
        ),
    )
    val folderView: StateFlow<FolderView> = current.asStateFlow()

    private val searches = MutableStateFlow(prefs.getString("searches", "")!!.split('\n').filter { it.isNotEmpty() })
    /** Wat er onlangs gezocht is, de laatste eerst. */
    val recentSearches: StateFlow<List<String>> = searches.asStateFlow()

    fun addSearch(query: String) {
        val text = query.trim().replace('\n', ' ')
        if (text.isNotEmpty()) storeSearches((listOf(text) + searches.value.filter { !it.equals(text, true) }).take(10))
    }

    fun removeSearch(query: String) = storeSearches(searches.value - query)

    fun clearSearches() = storeSearches(emptyList())

    private fun storeSearches(list: List<String>) {
        searches.value = list
        prefs.edit { putString("searches", list.joinToString("\n")) }
    }

    /** Raster of lijst in de Bibliotheek. */
    var libraryGrid: Boolean
        get() = prefs.getBoolean("libraryGrid", false)
        set(value) = prefs.edit { putBoolean("libraryGrid", value) }

    /** Muziekinfo uit de bestanden lezen als aanvulling op mappen en namen. */
    private val tags = MutableStateFlow(prefs.getBoolean("readTags", true))
    val readTags: StateFlow<Boolean> = tags.asStateFlow()

    fun setReadTags(enabled: Boolean) {
        tags.value = enabled
        prefs.edit { putBoolean("readTags", enabled) }
    }

    fun set(view: FolderView) {
        current.value = view
        prefs.edit {
            putBoolean("grid", view.grid)
            putInt("sort", view.sort.ordinal)
        }
    }
}
