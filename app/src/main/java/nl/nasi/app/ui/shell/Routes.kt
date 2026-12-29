package nl.nasi.app.ui.shell

import android.net.Uri
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.home.HomeKind

object Routes {
    const val VIDEOS = "videos?chip={chip}"
    const val PHOTO_FOLDER = "photofolder?uri={uri}"
    const val MUSIC = "music?chip={chip}"
    const val SEARCH = "search?within={within}"
    const val SEARCH_ALL = "search"
    const val FOLDERS = "folders"
    const val ARTIST = "artist?key={key}"
    const val ALBUM = "album?key={key}"
    const val SERIES = "series?key={key}"
    const val TRANSFERS = "transfers"
    const val SETTINGS = "settings"
    const val ACCOUNT = "account"
    const val FOLDER = "folder?uri={uri}"
    const val VIEWER = "viewer?uri={uri}&origin={origin}"
    const val VIDEO = "video?uri={uri}"
    const val CAROUSEL = "carousel?uri={uri}&kind={kind}&start={start}&home={home}"
    const val DOCUMENT = "document?uri={uri}"
    const val BACKUP = "backup"
    const val BACKUP_REVIEW = "backup/review"
    const val BACKUP_TRASH = "backup/trash"

    /** Elk hoofdscherm is een eigen bestemming, zodat elk tabblad zijn eigen stapel houdt. */
    fun home(kind: HomeKind): String = "home/${kind.name}"
    fun videos(chip: Int = 0) = "videos?chip=$chip"
    fun music(chip: Int = 0) = "music?chip=$chip"
    fun searchIn(folder: NasPath) = "search?within=${encode(folder)}"
    fun artist(key: String) = "artist?key=${Uri.encode(key)}"
    fun album(key: String) = "album?key=${Uri.encode(key)}"
    fun series(key: String) = "series?key=${Uri.encode(key)}"
    fun photoFolder(path: NasPath) = "photofolder?uri=${encode(path)}"
    fun folder(path: NasPath) = "folder?uri=${encode(path)}"
    fun viewer(path: NasPath, origin: Origin) = "viewer?uri=${encode(path)}&origin=${origin.name}"
    fun video(path: NasPath) = "video?uri=${encode(path)}"
    /** Met [home] de thuisvideo's van de map in plaats van de films. */
    fun carousel(path: NasPath, kind: HomeKind, start: NasPath? = null, home: Boolean = false) =
        "carousel?uri=${encode(path)}&kind=${kind.name}&home=$home" + start?.let { "&start=${encode(it)}" }.orEmpty()
    fun document(path: NasPath) = "document?uri=${encode(path)}"

    private fun encode(path: NasPath): String = Uri.encode(path.toUriString())

    /** Schermen die de hele ruimte gebruiken, zonder paneel, onderbalk en minispeler. */
    fun isFullscreen(route: String?) = route == VIEWER || route == VIDEO ||
        route == CAROUSEL || route == DOCUMENT
}
