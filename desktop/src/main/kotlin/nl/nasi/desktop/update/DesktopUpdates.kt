package nl.nasi.desktop.update

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import nl.nasi.app.data.settings.Prefs
import nl.nasi.app.data.update.AppVersion
import nl.nasi.app.data.update.Checksum
import nl.nasi.app.data.update.Release
import nl.nasi.app.data.update.ReleaseParser
import nl.nasi.app.data.update.UpdateClient
import java.io.File
import java.io.IOException

private const val DAY_MS = 24L * 60 * 60 * 1000
private const val KEY_AUTO = "automatic"
private const val KEY_CHECKED = "checkedAt"
private const val KEY_RELEASE = "releases"

sealed interface DesktopUpdate {
    data object Idle : DesktopUpdate
    data object Checking : DesktopUpdate
    data object UpToDate : DesktopUpdate
    data class Available(val release: Release, val message: String? = null) : DesktopUpdate
    data class Downloading(val release: Release, val percent: Int) : DesktopUpdate
    /** Gedownload en gecontroleerd; installeren pas als de gebruiker daarop klikt. */
    data class Ready(val release: Release, val installer: File) : DesktopUpdate
    data class Failed(val message: String) : DesktopUpdate
}

/** Zoekt op dezelfde plek als de telefoon naar een nieuwe versie voor Windows. */
class DesktopUpdates(
    private val scope: CoroutineScope,
    apiUrl: String,
    private val currentVersion: String,
    private val prefs: Prefs,
    private val folder: File,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Start het installatiebestand. */
    private val run: (File) -> Unit = { ProcessBuilder(it.absolutePath).start() },
) {
    private val client = UpdateClient(apiUrl)
    private val current = MutableStateFlow(remembered())
    val state: StateFlow<DesktopUpdate> = current.asStateFlow()

    private val auto = MutableStateFlow(prefs.getBoolean(KEY_AUTO, true))
    val automatic: StateFlow<Boolean> = auto.asStateFlow()

    fun setAutomatic(enabled: Boolean) {
        auto.value = enabled
        prefs.edit { putBoolean(KEY_AUTO, enabled) }
    }

    /** Bij het starten: hooguit eens per dag, en stil als het niet lukt. */
    fun checkIfDue() {
        if (!auto.value || clock() - (prefs.getString(KEY_CHECKED, null)?.toLongOrNull() ?: 0) in 0 until DAY_MS) return
        check(silent = true)
    }

    fun check(silent: Boolean = false) {
        if (current.value is DesktopUpdate.Downloading) return
        if (!silent) current.value = DesktopUpdate.Checking
        scope.launch(Dispatchers.IO) {
            try {
                val json = client.listJson()
                prefs.edit {
                    putString(KEY_CHECKED, clock().toString())
                    putString(KEY_RELEASE, json.orEmpty())
                }
                val release = json?.let(::newer)
                current.value = when {
                    release != null -> DesktopUpdate.Available(release)
                    silent -> DesktopUpdate.Idle
                    else -> DesktopUpdate.UpToDate
                }
            } catch (_: IOException) {
                if (!silent) current.value = DesktopUpdate.Failed("Zoeken lukte niet. Probeer het later nog eens.")
            }
        }
    }

    fun download() {
        val release = (current.value as? DesktopUpdate.Available)?.release ?: return
        current.value = DesktopUpdate.Downloading(release, 0)
        scope.launch(Dispatchers.IO) { fetch(release) }
    }

    private fun fetch(release: Release) {
        folder.deleteRecursively()
        folder.mkdirs()
        val file = File(folder, "Nasi-Windows-${release.version}.exe")
        current.value = try {
            client.download(release.fileUrl, file, { showProgress(release, it) }) { false }
            val published = client.text(release.checksumUrl)
            if (Checksum.matches(file, published)) {
                checksum = published
                DesktopUpdate.Ready(release, file)
            } else {
                file.delete()
                DesktopUpdate.Available(release, "Dit bestand is niet te vertrouwen en is verwijderd.")
            }
        } catch (_: IOException) {
            file.delete()
            DesktopUpdate.Available(release, "Downloaden lukte niet. Probeer het nog eens.")
        }
    }

    @Volatile private var checksum = ""

    /** Waar als de installatie gestart is; dan moet Nasi dicht. */
    fun install(): Boolean {
        val ready = current.value as? DesktopUpdate.Ready ?: return false
        // Nog een keer kijken: het bestand stond intussen op schijf.
        val trusted = runCatching { Checksum.matches(ready.installer, checksum) }.getOrDefault(false)
        if (trusted && runCatching { run(ready.installer) }.isSuccess) return true
        current.value = DesktopUpdate.Available(ready.release, "Installeren lukte niet. Probeer het nog eens.")
        return false
    }

    private fun showProgress(release: Release, bytes: Long) {
        val percent = if (release.size > 0) (bytes * 100 / release.size).toInt().coerceAtMost(100) else 0
        current.value = DesktopUpdate.Downloading(release, percent)
    }

    private fun newer(json: String): Release? {
        val release = ReleaseParser.parseWindows(json) ?: return null
        val installed = AppVersion.parse(currentVersion) ?: return null
        return release.takeIf { it.version > installed }
    }

    /** Een eerder gevonden uitgave blijft zichtbaar na opnieuw starten. */
    private fun remembered(): DesktopUpdate {
        val release = prefs.getString(KEY_RELEASE, null)?.let(::newer)
        return if (release != null) DesktopUpdate.Available(release) else DesktopUpdate.Idle
    }
}
