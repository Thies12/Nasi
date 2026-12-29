package nl.nasi.desktop

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import java.awt.Desktop
import java.io.File
import java.security.MessageDigest

sealed interface Opening {
    data class Busy(val entry: NasEntry, val percent: Int) : Opening
    data class Failed(val entry: NasEntry, val message: String) : Opening
    /** Een soort die Nasi nooit start; alleen downloaden. */
    data class OnlyDownload(val entry: NasEntry) : Opening
}

/** Haalt een bestand naar een tijdelijke map en opent het in het standaardprogramma van Windows. */
class Opener(private val scope: CoroutineScope, private val client: () -> NasClient?) {
    private val mutable = MutableStateFlow<Opening?>(null)
    val opening: StateFlow<Opening?> = mutable
    private var job: Job? = null

    fun open(entry: NasEntry) {
        job?.cancel()
        if (!mayOpen(entry.name)) {
            mutable.value = Opening.OnlyDownload(entry)
            return
        }
        mutable.value = Opening.Busy(entry, 0)
        job = scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { fetch(entry) }
                withContext(Dispatchers.IO) { Desktop.getDesktop().open(file) }
                mutable.value = null
            } catch (error: Exception) {
                ensureActive()
                mutable.value = Opening.Failed(entry, error.message ?: "Geen programma gevonden voor dit bestand.")
            }
        }
    }

    fun dismiss() {
        job?.cancel()
        mutable.value = null
    }

    private fun CoroutineScope.fetch(entry: NasEntry): File {
        val nas = checkNotNull(client()) { "Je bent niet ingelogd." }
        val key = "${entry.path.toUriString()}|${entry.modified}|${entry.size}"
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).take(8)
            .joinToString("") { "%02x".format(it) }
        val folder = File(Places.opened, hash).apply { mkdirs() }
        val file = File(folder, safeName(entry.name))
        if (file.length() == entry.size && entry.size > 0) return file
        val part = File(folder, "deel.part")
        try {
            part.outputStream().use { out ->
                nas.download(entry.path, out, onProgress = { bytes ->
                    val percent = if (entry.size > 0) (bytes * 100 / entry.size).toInt() else 0
                    if (isActive) mutable.value = Opening.Busy(entry, percent)
                }, isCancelled = { !isActive })
            }
            file.delete()
            check(part.renameTo(file)) { "Bewaren lukte niet." }
        } finally {
            part.delete()
        }
        if (needsMark(entry.name)) markFromElsewhere(file)
        return file
    }

    companion object {
        /** Weg wat eerder geopend is; wat nog in gebruik is blijft tot de volgende keer. */
        fun clean() {
            Places.opened.listFiles()?.forEach { it.deleteRecursively() }
        }
    }
}
