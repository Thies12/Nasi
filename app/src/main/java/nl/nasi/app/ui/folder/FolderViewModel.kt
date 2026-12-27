package nl.nasi.app.ui.folder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.AppContainer
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.transfer.TransferDirection
import nl.nasi.app.data.transfer.TransferState

data class FolderState(
    val loading: Boolean = true,
    /** null zolang de map nog niet opgehaald is. */
    val entries: List<NasEntry>? = null,
    val error: String? = null,
    /** null zolang onbekend. */
    val canWrite: Boolean? = null,
    val selected: Set<NasPath> = emptySet(),
    val notice: String? = null,
)

class FolderViewModel(private val container: AppContainer, val folder: NasPath) : ViewModel() {
    private val mutable = MutableStateFlow(FolderState())
    val state: StateFlow<FolderState> = mutable.asStateFlow()
    private var job: Job? = null

    init {
        // Waar je kijkt gaat de scan het eerst verder.
        container.mediaIndex.focus = folder
        load()
        refreshAfterUploads()
    }

    /** Hier en niet in het scherm: na een upload staat het scherm Overdracht open. */
    private fun refreshAfterUploads() {
        viewModelScope.launch {
            container.transferManager.transfers
                .map { list -> list.count { it.direction == TransferDirection.UPLOAD && it.state == TransferState.DONE } }
                .distinctUntilChanged()
                .drop(1)
                .collect { load() }
        }
    }

    fun load() {
        job?.cancel()
        mutable.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch {
            try {
                val (entries, writable) = withContext(Dispatchers.IO) {
                    val nas = container.requireClient()
                    nas.list(folder) to nas.canWrite(folder)
                }
                mutable.update { it.copy(loading = false, entries = entries, canWrite = writable) }
                container.account.value?.let { container.mediaIndex.folderListed(it, folder, entries) }
            } catch (error: NasException) {
                mutable.update { it.copy(loading = false, error = error.message) }
            }
        }
    }

    fun createFolder(name: String, onCreated: () -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { container.requireClient().createFolder(folder, name.trim()) }
                onCreated()
                load()
            } catch (error: NasException) {
                mutable.update { it.copy(notice = error.message) }
            }
        }
    }

    fun toggle(entry: NasEntry) = mutable.update {
        it.copy(selected = if (entry.path in it.selected) it.selected - entry.path else it.selected + entry.path)
    }

    fun clearSelection() = mutable.update { it.copy(selected = emptySet()) }

    fun noticeShown() = mutable.update { it.copy(notice = null) }

    fun selectedEntries(): List<NasEntry> =
        mutable.value.run { entries.orEmpty().filter { it.path in selected } }
}
