package nl.nasi.app.data.backup

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.InputStream

/** Eén foto of video op de telefoon. */
data class PhoneItem(
    val mediaId: Long,
    val volume: String,
    val name: String,
    val size: Long,
    val taken: Long,
    val bucketId: String,
    val bucketName: String = "",
    val isVideo: Boolean = false,
    /** Staat in het mapje van de camera. */
    val isCamera: Boolean = false,
) {
    val uri: Uri
        get() = ContentUris.withAppendedId(
            if (isVideo) MediaStore.Video.Media.getContentUri(volume) else MediaStore.Images.Media.getContentUri(volume),
            mediaId,
        )
}

/** [volumes] zijn de opslagplekken die echt gelezen konden worden. */
data class Gallery(val items: List<PhoneItem>, val volumes: Set<String>)

data class PhoneAlbum(val id: String, val name: String, val count: Int, val cover: PhoneItem, val isCamera: Boolean)

/** De albums, de camera eerst en daarna de grootste. */
fun albumsOf(items: List<PhoneItem>): List<PhoneAlbum> = items.groupBy { it.bucketId }
    .map { (id, found) ->
        val cover = found.maxBy { it.taken }
        PhoneAlbum(id, cover.bucketName, found.size, cover, found.any { it.isCamera })
    }
    .sortedWith(compareByDescending<PhoneAlbum> { it.isCamera }.thenByDescending { it.count })

/** Leest de galerij van de telefoon. Blokkeert. */
class PhoneGallery(private val context: Context) {
    private val resolver: ContentResolver get() = context.contentResolver

    fun read(): Gallery {
        val items = ArrayList<PhoneItem>()
        val volumes = HashSet<String>()
        for (volume in MediaStore.getExternalVolumeNames(context)) {
            val images = runCatching { query(volume, video = false) }.getOrNull() ?: continue
            val videos = runCatching { query(volume, video = true) }.getOrNull() ?: continue
            items += images
            items += videos
            volumes += volume
        }
        return Gallery(items, volumes)
    }

    /** Het originele bestand, met de plek van de opname als dat mag. */
    fun open(item: PhoneItem): InputStream {
        val location = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_MEDIA_LOCATION)
        if (location == PackageManager.PERMISSION_GRANTED) {
            val original = runCatching { resolver.openInputStream(MediaStore.setRequireOriginal(item.uri)) }.getOrNull()
            if (original != null) return original
        }
        return checkNotNull(resolver.openInputStream(item.uri))
    }

    /** Null als de vraag mislukt is; dat is iets anders dan een lege galerij. */
    private fun query(volume: String, video: Boolean): List<PhoneItem>? {
        val table = if (video) MediaStore.Video.Media.getContentUri(volume)
        else MediaStore.Images.Media.getContentUri(volume)
        val columns = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_TAKEN,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH,
        )
        val ready = "${MediaStore.MediaColumns.IS_PENDING} = 0"
        return resolver.query(table, columns, ready, null, null)?.use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    val taken = cursor.getLong(3).takeIf { it > 0 } ?: (cursor.getLong(4) * 1000)
                    add(
                        PhoneItem(
                            mediaId = id,
                            volume = volume,
                            name = cursor.getString(1) ?: "bestand-$id",
                            size = cursor.getLong(2),
                            taken = taken,
                            bucketId = cursor.getString(5).orEmpty(),
                            bucketName = cursor.getString(6) ?: "Overig",
                            isVideo = video,
                            isCamera = cursor.getString(7).orEmpty().startsWith("DCIM/Camera", ignoreCase = true),
                        ),
                    )
                }
            }
        }
    }
}
