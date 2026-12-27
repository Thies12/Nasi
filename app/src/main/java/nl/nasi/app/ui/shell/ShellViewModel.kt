package nl.nasi.app.ui.shell

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nl.nasi.app.AppContainer
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException

sealed interface Opening {
    data class Busy(val entry: NasEntry, val percent: Int) : Opening
    data class Ready(val intent: Intent) : Opening
    data class Failed(val entry: NasEntry, val message: String) : Opening
}

/** Haalt een ander soort bestand op om het in een andere app te openen. */
class ShellViewModel(private val container: AppContainer) : ViewModel() {
    private val mutable = MutableStateFlow<Opening?>(null)
    val opening: StateFlow<Opening?> = mutable.asStateFlow()
    private var job: Job? = null

    fun open(entry: NasEntry) {
        job?.cancel()
        mutable.value = Opening.Busy(entry, 0)
        job = viewModelScope.launch {
            try {
                val uri = container.openFile.fetch(entry) { bytes ->
                    val percent = if (entry.size > 0) (bytes * 100 / entry.size).toInt() else 0
                    // Na annuleren mag het venster niet terugkomen.
                    val shown = mutable.value as? Opening.Busy
                    if (shown != null) mutable.compareAndSet(shown, Opening.Busy(entry, percent))
                }
                mutable.value = Opening.Ready(container.openFile.viewIntent(uri, entry))
            } catch (error: NasException) {
                mutable.value = Opening.Failed(entry, error.message.orEmpty())
            }
        }
    }

    fun dismiss() {
        job?.cancel()
        mutable.value = null
    }
}
