package nl.nasi.app.data.transfer

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import java.io.File
import java.security.MessageDigest

/** Haalt een bestand naar de cache om het in een andere app te openen. */
class OpenFile(private val context: Context, private val client: () -> NasClient?) {
    private val root get() = File(context.cacheDir, "open")

    /** Zet het bestand in de cache (als het er nog niet staat) en geeft de plek op dit apparaat. */
    suspend fun file(entry: NasEntry, onProgress: (Long) -> Unit = {}): File = withContext(Dispatchers.IO) {
        val target = File(folderFor(entry), entry.name)
        if (!target.isFile || target.length() != entry.size) {
            download(entry, target, onProgress) { !isActive }
        }
        target
    }

    suspend fun fetch(entry: NasEntry, onProgress: (Long) -> Unit = {}): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.files", file(entry, onProgress))

    /** Intent om met startActivity te openen; vang ActivityNotFoundException af. */
    fun viewIntent(uri: Uri, entry: NasEntry): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mimeTypeOf(entry.name))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    fun clear() {
        root.deleteRecursively()
    }

    /** Een andere versie van het bestand krijgt een andere map. */
    private fun folderFor(entry: NasEntry): File {
        val key = "${entry.path.toUriString()}|${entry.modified}|${entry.size}"
        val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        return File(root, hash.take(8).joinToString("") { "%02x".format(it) }).apply { mkdirs() }
    }

    private fun download(entry: NasEntry, target: File, onProgress: (Long) -> Unit, isCancelled: () -> Boolean) {
        val nas = client() ?: throw NasException(NasException.Reason.OTHER, "Je bent niet ingelogd.")
        val draft = File(target.parentFile, ".part")
        try {
            draft.outputStream().use { nas.download(entry.path, it, onProgress, isCancelled) }
            if (!draft.renameTo(target)) throw NasException(NasException.Reason.OTHER, "Kan niet opslaan op dit apparaat.")
        } finally {
            draft.delete()
        }
    }
}
