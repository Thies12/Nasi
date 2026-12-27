package nl.nasi.app.ui.panel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.AppContainer
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath

sealed interface Children {
    data object Loading : Children
    data class Loaded(val folders: List<NasPath>) : Children
    data class Failed(val message: String) : Children
}

data class TreeState(
    val expanded: Set<NasPath> = emptySet(),
    val children: Map<NasPath, Children> = emptyMap(),
)

/** De uitklapbare mappenboom; elke map wordt pas geladen als je hem openklapt. */
class TreeViewModel(private val container: AppContainer, private val saved: SavedStateHandle) : ViewModel() {
    private val mutable = MutableStateFlow(TreeState())
    val state: StateFlow<TreeState> = mutable.asStateFlow()

    init {
        val earlier = saved.get<Array<String>>(KEY)
        if (earlier != null) earlier.forEach { expand(NasPath.parse(it)) } else expandRoots()
        // Na uitloggen of een ander account niets van de vorige bewaren.
        viewModelScope.launch {
            container.account.drop(1).collect {
                mutable.value = TreeState()
                remember()
                expandRoots()
            }
        }
    }

    /** Begin met de eerste laag open, zodat je meteen je mappen ziet. */
    private fun expandRoots() = container.account.value?.roots.orEmpty().forEach(::expand)

    fun toggle(folder: NasPath) {
        if (folder in mutable.value.expanded) collapse(folder) else expand(folder)
    }

    /** Klapt alle mappen boven de huidige open. */
    fun reveal(current: NasPath) {
        generateSequence(current.parent) { it.parent }.toList().reversed()
            .filter { it !in mutable.value.expanded }
            .forEach(::expand)
    }

    fun load(folder: NasPath) {
        if (mutable.value.children[folder] == Children.Loading) return
        put(folder, Children.Loading)
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    Children.Loaded(container.requireClient().list(folder).filter { it.isFolder }.map { it.path })
                } catch (error: NasException) {
                    Children.Failed(error.message.orEmpty())
                }
            }
            put(folder, result)
        }
    }

    private fun expand(folder: NasPath) {
        mutable.update { it.copy(expanded = it.expanded + folder) }
        remember()
        if (mutable.value.children[folder] !is Children.Loaded) load(folder)
    }

    private fun collapse(folder: NasPath) {
        mutable.update { it.copy(expanded = it.expanded - folder) }
        remember()
    }

    private fun put(folder: NasPath, children: Children) =
        mutable.update { it.copy(children = it.children + (folder to children)) }

    private fun remember() {
        saved[KEY] = mutable.value.expanded.map { it.toUriString() }.toTypedArray()
    }

    /** Na uploaden of een nieuwe map: opnieuw ophalen als die map al geladen was. */
    fun refresh(folder: NasPath) {
        if (folder in mutable.value.children) load(folder)
    }

    private companion object {
        const val KEY = "expanded"
    }
}
