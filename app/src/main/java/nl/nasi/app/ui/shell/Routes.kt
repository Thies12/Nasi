package nl.nasi.app.ui.shell

import android.net.Uri
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.Origin

object Routes {
    const val START = "start"
    const val VIDEOS = "videos?chip={chip}"
    const val PHOTOS = "photos?chip={chip}"
    const val MUSIC = "music?chip={chip}"
    const val SEARCH = "search?within={within}"
    const val SEARCH_ALL = "search"
    const val LIBRARY = "library"
    const val FOLDERS = "folders"
    const val ARTIST = "artist?key={key}"
    const val ALBUM = "album?key={key}"
    const val SERIES = "series?key={key}"

    fun videos(chip: Int = 0) = "videos?chip=$chip"
    fun photos(chip: Int = 0) = "photos?chip=$chip"
    fun music(chip: Int = 0) = "music?chip=$chip"
    fun searchIn(folder: NasPath) = "search?within=${encode(folder)}"
    fun artist(key: String) = "artist?key=${Uri.encode(key)}"
    fun album(key: String) = "album?key=${Uri.encode(key)}"
    fun series(key: String) = "series?key=${Uri.encode(key)}"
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
