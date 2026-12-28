package nl.nasi.app.ui.document

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.AppContainer
import nl.nasi.app.data.document.DocumentException
import nl.nasi.app.data.document.DocumentType
import nl.nasi.app.data.document.documentBody
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import java.io.File
import java.io.IOException

sealed interface DocumentState {
    /** [percent] is null zolang de voortgang niet bekend is. */
    data class Loading(val percent: Int? = null) : DocumentState
    data class Pdf(val pages: PdfPages) : DocumentState

    /** [body] is de inhoud voor de webpagina; [simplified] als de opmaak nagemaakt is. */
    data class Page(val body: String, val simplified: Boolean) : DocumentState
    data class Failed(val message: String) : DocumentState
}

/** Haalt een document op en maakt het klaar om te tonen. */
class DocumentViewModel(private val container: AppContainer, private val path: NasPath) : ViewModel() {
    private val mutableState = MutableStateFlow<DocumentState>(DocumentState.Loading())
    val state: StateFlow<DocumentState> = mutableState.asStateFlow()

    private val mutableEntry = MutableStateFlow<NasEntry?>(null)

    /** Null tot bekend is hoe groot het bestand is en van wanneer. */
    val entry: StateFlow<NasEntry?> = mutableEntry.asStateFlow()

    private var job: Job? = null

    init {
        load()
    }

    fun load() {
        job?.cancel()
        closePdf()
        mutableState.value = DocumentState.Loading()
        job = viewModelScope.launch {
            mutableState.value = try {
                show()
            } catch (error: CancellationException) {
                throw error
            } catch (error: DocumentException) {
                DocumentState.Failed(error.message.orEmpty())
            } catch (error: NasException) {
                DocumentState.Failed(error.message.orEmpty())
            } catch (_: SecurityException) {
                DocumentState.Failed("Deze pdf is beveiligd met een wachtwoord.")
            } catch (_: IOException) {
                DocumentState.Failed("Dit document is beschadigd of kan niet gelezen worden.")
            } catch (_: OutOfMemoryError) {
                DocumentState.Failed("Dit document is te groot om hier te tonen.")
            } catch (_: Exception) {
                DocumentState.Failed("Dit document is beschadigd of kan niet gelezen worden.")
            }
        }
    }

    /** Haalt het bestand zo nodig op; gooit [NasException] als dat niet lukt. */
    suspend fun externalIntent(): Intent {
        val found = entry.value ?: findEntry()
        return container.openFile.viewIntent(container.openFile.fetch(found), found)
    }

    private suspend fun show(): DocumentState {
        val found = findEntry()
        val type = DocumentType.of(found.name) ?: throw DocumentException("Nasi kan dit soort bestand niet tonen.")
        val file = download(found)
        if (type == DocumentType.PDF) return DocumentState.Pdf(withContext(Dispatchers.IO) { PdfPages.open(file) })
        val body = withContext(Dispatchers.IO) { documentBody(file, type) }
        return DocumentState.Page(body, type.isOffice)
    }

    /** Grootte en datum komen niet mee in de route. */
    private suspend fun findEntry(): NasEntry = withContext(Dispatchers.IO) {
        val folder = path.parent ?: throw NasException(NasException.Reason.NOT_FOUND)
        val found = container.requireClient().list(folder).firstOrNull { it.path == path }
            ?: throw NasException(NasException.Reason.NOT_FOUND)
        mutableEntry.value = found
        found
    }

    private suspend fun download(found: NasEntry): File = container.openFile.file(found) { bytes ->
        if (found.size > 0) mutableState.value = DocumentState.Loading((bytes * 100 / found.size).toInt())
    }

    private fun closePdf() {
        (mutableState.value as? DocumentState.Pdf)?.pages?.close()
    }

    override fun onCleared() {
        closePdf()
    }
}
