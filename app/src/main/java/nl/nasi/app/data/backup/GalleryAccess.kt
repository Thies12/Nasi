package nl.nasi.app.data.backup

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/** Hoeveel van de galerij de app mag zien. PARTIAL: alleen een deel dat de gebruiker koos. */
enum class GalleryAccess { FULL, PARTIAL, NONE }

fun galleryAccess(context: Context): GalleryAccess {
    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    if (Build.VERSION.SDK_INT < 33) {
        return if (granted(Manifest.permission.READ_EXTERNAL_STORAGE)) GalleryAccess.FULL else GalleryAccess.NONE
    }
    val images = granted(Manifest.permission.READ_MEDIA_IMAGES)
    val videos = granted(Manifest.permission.READ_MEDIA_VIDEO)
    if (images && videos) return GalleryAccess.FULL
    val chosen = Build.VERSION.SDK_INT >= 34 && granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    return if (images || videos || chosen) GalleryAccess.PARTIAL else GalleryAccess.NONE
}

/** Alles wat de back-up aan de gebruiker vraagt. */
fun backupPermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= 33) {
        add(Manifest.permission.READ_MEDIA_IMAGES)
        add(Manifest.permission.READ_MEDIA_VIDEO)
        if (Build.VERSION.SDK_INT >= 34) add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        add(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        add(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    add(Manifest.permission.ACCESS_MEDIA_LOCATION)
}.toTypedArray()
