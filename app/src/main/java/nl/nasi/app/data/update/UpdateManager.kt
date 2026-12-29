package nl.nasi.app.data.update

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release, val message: String? = null, val isError: Boolean = false) : UpdateState
    data class Downloading(val release: Release, val percent: Int) : UpdateState
    /** Android moet eerst toestemming krijgen om apps uit Nasi te installeren. */
    data class NeedsPermission(val release: Release) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/** Zoekt, downloadt, controleert en installeert nieuwe versies. */
class UpdateManager(
    context: Context,
    private val scope: CoroutineScope,
    apiUrl: String,
    private val currentVersion: String,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val app = context.applicationContext
    private val client = UpdateClient(apiUrl)
    private val verifier = ApkVerifier(app)
    private val installer = ApkInstaller(app)
    private val prefs = app.getSharedPreferences("updates", Context.MODE_PRIVATE)
    private val folder get() = File(app.cacheDir, "update")

    private val current = MutableStateFlow(remembered())
    val state: StateFlow<UpdateState> = current.asStateFlow()

    private val auto = MutableStateFlow(prefs.getBoolean(KEY_AUTO, true))
    val automatic: StateFlow<Boolean> = auto.asStateFlow()

    fun setAutomatic(enabled: Boolean) {
        auto.value = enabled
        prefs.edit { putBoolean(KEY_AUTO, enabled) }
    }

    /** Bij het starten: hooguit eens per dag, en stil als het niet lukt. */
    fun checkIfDue() {
        if (!auto.value || clock() - prefs.getLong(KEY_CHECKED, 0) in 0 until DAY_MS) return
        check(silent = true)
    }

    fun check(silent: Boolean = false) {
        if (isBusy()) return
        if (!silent) current.value = UpdateState.Checking
        scope.launch(Dispatchers.IO) {
            try {
                val json = client.latestJson()
                prefs.edit { putLong(KEY_CHECKED, clock()).putString(KEY_RELEASE, json) }
                val release = json?.let(::newer)
                current.value = when {
                    release != null -> UpdateState.Available(release)
                    silent -> UpdateState.Idle
                    else -> UpdateState.UpToDate
                }
            } catch (_: IOException) {
                if (!silent) current.value = UpdateState.Failed("Zoeken lukte niet. Probeer het later nog eens.")
            }
        }
    }

    fun permissionIntent(): Intent = installer.permissionIntent()

    fun update() {
        val release = when (val now = current.value) {
            is UpdateState.Available -> now.release
            is UpdateState.NeedsPermission -> now.release
            else -> return
        }
        if (!installer.isAllowed()) {
            current.value = UpdateState.NeedsPermission(release)
            return
        }
        current.value = UpdateState.Downloading(release, 0)
        scope.launch(Dispatchers.IO) { downloadAndInstall(release) }
    }

    internal fun awaitingConfirmation() {
        val now = current.value as? UpdateState.Installing ?: return
        current.value = UpdateState.Available(now.release, "Bevestig de installatie in het venster van Android.")
    }

    internal fun installStopped() {
        val release = when (val now = current.value) {
            is UpdateState.Installing -> now.release
            is UpdateState.Available -> now.release
            else -> return
        }
        current.value = UpdateState.Available(release, "Het installeren is niet gelukt of afgebroken.", isError = true)
    }

    private fun CoroutineScope.downloadAndInstall(release: Release) {
        folder.deleteRecursively()
        folder.mkdirs()
        val apk = File(folder, "Nasi-${release.version}.apk")
        try {
            client.download(release.fileUrl, apk, { showProgress(release, it) }) { false }
            ensureActive()
            val checksum = client.text(release.checksumUrl)
            if (!Checksum.matches(apk, checksum) || !verifier.isValidUpdate(apk)) {
                apk.delete()
                current.value = UpdateState.Available(release, "Dit bestand is niet te vertrouwen en is verwijderd.", isError = true)
                return
            }
            current.value = UpdateState.Installing(release)
            installer.install(apk)
        } catch (_: Exception) {
            apk.delete()
            current.value = UpdateState.Available(release, "Bijwerken lukte niet. Probeer het nog eens.", isError = true)
        }
    }

    private fun showProgress(release: Release, bytes: Long) {
        val percent = if (release.size > 0) (bytes * 100 / release.size).toInt().coerceAtMost(100) else 0
        current.value = UpdateState.Downloading(release, percent)
    }

    private fun isBusy() = current.value.let { it is UpdateState.Downloading || it is UpdateState.Installing }

    private fun newer(json: String): Release? {
        val release = ReleaseParser.parse(json) ?: return null
        val installed = AppVersion.parse(currentVersion) ?: return null
        return release.takeIf { it.version > installed }
    }

    /** Een eerder gevonden uitgave blijft zichtbaar na opnieuw starten. */
    private fun remembered(): UpdateState {
        val release = prefs.getString(KEY_RELEASE, null)?.let(::newer)
        return if (release != null) UpdateState.Available(release) else UpdateState.Idle
    }

    private companion object {
        const val DAY_MS = 24L * 60 * 60 * 1000
        const val KEY_AUTO = "automatic"
        const val KEY_CHECKED = "checkedAt"
        const val KEY_RELEASE = "release"
    }
}
