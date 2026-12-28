package nl.nasi.app.data.settings

import nl.nasi.app.ui.theme.tintIndex
import nl.nasi.app.ui.theme.tintAt
import nl.nasi.app.ui.theme.Tint
import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.theme.ThemeMode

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

    private val theme = MutableStateFlow(
        ThemeMode.entries.firstOrNull { it.name == prefs.getString("theme", null) } ?: ThemeMode.SYSTEM,
    )
    val themeMode: StateFlow<ThemeMode> = theme.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        theme.value = mode
        prefs.edit { putString("theme", mode.name) }
    }

    private val cases = MutableStateFlow(HomeKind.entries.filter { prefs.getBoolean(caseKey(it), false) }.toSet())
    /** Op welke hoofdschermen de mappen als cd's of videobanden staan. */
    val caseViews: StateFlow<Set<HomeKind>> = cases.asStateFlow()

    fun setCaseView(kind: HomeKind, on: Boolean) {
        cases.value = if (on) cases.value + kind else cases.value - kind
        prefs.edit { putBoolean(caseKey(kind), on) }
    }

    private fun caseKey(kind: HomeKind) = "cases-${kind.name}"

    private val bar = MutableStateFlow(tintAt(prefs.getInt("barTint", -1)))
    /** De laatste kleur van de speler, voor de onderbalk; null als er nog nooit iets speelde. */
    val barTint: StateFlow<Tint?> = bar.asStateFlow()

    fun rememberBarTint(tint: Tint) {
        if (tint == bar.value) return
        val index = tintIndex(tint) ?: return
        bar.value = tint
        prefs.edit { putInt("barTint", index) }
    }

    fun set(view: FolderView) {
        current.value = view
        prefs.edit {
            putBoolean("grid", view.grid)
            putInt("sort", view.sort.ordinal)
        }
    }
}
