package nl.nasi.app.data.transfer

import android.content.ContentResolver
import android.content.ContentValues
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap

internal data class LocalFileInfo(val name: String, val size: Long?)

/** Naam en grootte van een gekozen bestand. */
internal fun ContentResolver.fileInfo(uri: Uri): LocalFileInfo {
    val fallback = uri.lastPathSegment?.substringAfterLast('/') ?: "bestand"
    val columns = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
    val found = runCatching {
        query(uri, columns, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val name = cursor.getString(0) ?: fallback
            LocalFileInfo(name, if (cursor.isNull(1)) null else cursor.getLong(1))
        }
    }.getOrNull()
    return found ?: LocalFileInfo(fallback, null)
}

fun mimeTypeOf(name: String): String =
    MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
        ?: "application/octet-stream"

/** Maakt een nog onzichtbare regel in Downloads/Nasi. */
internal fun ContentResolver.createPendingDownload(name: String): Uri? {
    val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, name)
        put(MediaStore.Downloads.MIME_TYPE, mimeTypeOf(name))
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Nasi")
        put(MediaStore.Downloads.IS_PENDING, 1)
    }
    return insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
}

internal fun ContentResolver.publishDownload(uri: Uri) {
    update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
}

internal fun ContentResolver.removeDownload(uri: Uri) {
    runCatching { delete(uri, null, null) }
}
