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

    fun set(view: FolderView) {
        current.value = view
        prefs.edit {
            putBoolean("grid", view.grid)
            putInt("sort", view.sort.ordinal)
        }
    }
}
