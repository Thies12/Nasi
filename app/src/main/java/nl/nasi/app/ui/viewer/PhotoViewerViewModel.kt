package nl.nasi.app.ui.viewer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.AppContainer
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.folder.sortedBy

data class ViewerState(val photos: List<NasEntry>? = null, val start: Int = 0, val error: String? = null)

/** Zoekt de foto's waar je doorheen kunt bladeren: de map, of alle foto's van het overzicht. */
class PhotoViewerViewModel(
    private val container: AppContainer,
    private val path: NasPath,
    private val origin: Origin,
) : ViewModel() {
    private val mutable = MutableStateFlow(ViewerState())
    val state: StateFlow<ViewerState> = mutable.asStateFlow()

    init {
        load()
    }

    fun load() {
        mutable.value = ViewerState()
        viewModelScope.launch {
            try {
                val photos = withContext(Dispatchers.IO) { find() }
                mutable.value = ViewerState(photos, photos.indexOfFirst { it.path == path }.coerceAtLeast(0))
            } catch (error: NasException) {
                mutable.value = ViewerState(error = error.message)
            }
        }
    }

    private fun find(): List<NasEntry> {
        val listed = fromIndex()
        if (listed.any { it.path == path }) return listed
        val folder = container.requireClient().list(checkNotNull(path.parent))
        return folder.filter { it.kind == FileKind.IMAGE }.sortedBy(container.uiPrefs.folderView.value.sort)
            .ifEmpty { throw NasException(NasException.Reason.NOT_FOUND) }
    }

    private fun fromIndex(): List<NasEntry> {
        val account = container.account.value
        val share = when (origin) {
            Origin.FOLDER -> return emptyList()
            Origin.PHOTOS_ALL -> null
            Origin.PHOTOS_PERSONAL -> account?.personalShare
            Origin.PHOTOS_SHARED -> account?.sharedShare
        }
        return container.mediaIndex.index.value?.ofKind(FileKind.IMAGE).orEmpty()
            .filter { share == null || it.path.share == share }
            .sortedByDescending { it.modified }
    }
}
