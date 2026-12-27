package nl.nasi.app.ui.shell

import android.net.Uri
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.Origin

object Routes {
    const val START = "start"
    const val VIDEOS = "videos"
    const val PHOTOS = "photos"
    const val MUSIC = "music"
    const val TRANSFERS = "transfers"
    const val SETTINGS = "settings"
    const val ACCOUNT = "account"
    const val PLAYER = "player"
    const val FOLDER = "folder?uri={uri}"
    const val VIEWER = "viewer?uri={uri}&origin={origin}"
    const val VIDEO = "video?uri={uri}"

    fun folder(path: NasPath) = "folder?uri=${encode(path)}"
    fun viewer(path: NasPath, origin: Origin) = "viewer?uri=${encode(path)}&origin=${origin.name}"
    fun video(path: NasPath) = "video?uri=${encode(path)}"

    private fun encode(path: NasPath): String = Uri.encode(path.toUriString())

    /** Schermen die de hele ruimte gebruiken, zonder paneel en minispeler. */
    fun isFullscreen(route: String?) = route == VIEWER || route == VIDEO || route == PLAYER
}
