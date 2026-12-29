package nl.nasi.app.ui.common

import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.staticCompositionLocalOf
import nl.nasi.app.AppContainer
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.home.HomeKind

val LocalContainer = staticCompositionLocalOf<AppContainer> { error("Geen AppContainer") }

/** Waar een bestand geopend wordt; bepaalt waar je doorheen kunt bladeren. */
enum class Origin { FOLDER, PHOTOS_ALL, PHOTOS_PERSONAL, PHOTOS_SHARED, PHOTO_FOLDER }

/** Wat schermen aan de rest van de app kunnen vragen. */
interface AppActions {
    /** Null als het paneel vast in beeld staat. */
    val openMenu: (() -> Unit)?

    /** Null als Zoeken al in beeld staat (paneel of onderbalk). */
    val openSearch: (() -> Unit)?

    /** [siblings] is de lijst waar [entry] in staat, voor de muziekwachtrij. */
    fun open(entry: NasEntry, siblings: List<NasEntry> = listOf(entry), origin: Origin = Origin.FOLDER)
    fun openFolder(path: NasPath)
    fun openPage(route: String)
    /** Naar een van de tabbladen onderaan. */
    fun openTab(kind: HomeKind)
    /**
     * Zegt dat [paths] (mappen met alles eronder, of losse bestanden) films of eigen video's zijn, of met null
     * weer automatisch; met ongedaan maken.
     */
    fun chooseKind(paths: List<NasPath>, kind: VideoKind?)
    fun download(entries: List<NasEntry>)
    fun playMusic(songs: List<NasEntry>, start: Int = 0, shuffle: Boolean = false)
    fun showTransfers()
    fun showAccount()
    fun back()
}

val LocalActions = staticCompositionLocalOf<AppActions> { error("Geen AppActions") }

/** Hoeveel cd- of bandenbakken er in beeld staan; zolang er een staat veegt het paneel niet mee. */
val LocalRackCount = staticCompositionLocalOf<MutableIntState> { error("Geen teller") }

/** De namen die mensen zien voor de gedeelde mappen. */
fun NasPath.displayName(account: NasAccount?): String = when {
    !isRoot -> name
    share == account?.personalShare -> "Mijn map"
    share == account?.sharedShare -> "Gezamenlijk"
    else -> name
}
