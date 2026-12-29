package nl.nasi.app.ui.shell

import androidx.navigation.NavHostController
import nl.nasi.app.AppContainer
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.AppActions
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.document.canShowDocument
import nl.nasi.app.ui.home.HomeKind

/** Beslist wat er gebeurt als je ergens op tikt. */
class ShellActions(
    private val container: AppContainer,
    private val navigation: NavHostController,
    private val shell: ShellViewModel,
    override val openMenu: (() -> Unit)?,
    override val openSearch: (() -> Unit)?,
    private val showPlayer: () -> Unit,
    private val selectTab: (HomeKind) -> Unit,
    private val notify: (String) -> Unit,
    private val notifyUndo: (String, () -> Unit) -> Unit,
) : AppActions {

    override fun open(entry: NasEntry, siblings: List<NasEntry>, origin: Origin) {
        if (entry.isFolder) return openFolder(entry.path)
        container.progressStore.addRecent(entry)
        when (entry.kind) {
            FileKind.IMAGE -> navigate(Routes.viewer(entry.path, origin))
            FileKind.VIDEO -> navigate(Routes.video(entry.path))
            FileKind.AUDIO -> {
                val songs = siblings.filter { it.kind == FileKind.AUDIO }.ifEmpty { listOf(entry) }
                playMusic(songs, songs.indexOfFirst { it.path == entry.path }.coerceAtLeast(0))
            }
            // Documenten toont Nasi zelf als dat kan; de rest gaat naar een andere app.
            else -> if (canShowDocument(entry.name)) navigate(Routes.document(entry.path)) else shell.open(entry)
        }
    }

    override fun openFolder(path: NasPath) = navigate(Routes.folder(path))

    override fun download(entries: List<NasEntry>) {
        val files = entries.filterNot { it.isFolder }
        if (files.isEmpty()) return
        container.transferManager.enqueueDownloads(files)
        notify(if (files.size == 1) "Downloaden naar Downloads/Nasi" else "${files.size} downloads gestart")
    }

    override fun playMusic(songs: List<NasEntry>, start: Int, shuffle: Boolean) {
        if (songs.isEmpty()) return
        val tv = container.cast.state.value
        if (tv.connected || tv.connecting != null) {
            container.cast.playMusic(songs, start, shuffle = shuffle)
        } else {
            container.music.play(songs, start, shuffle)
        }
        container.progressStore.addRecent(songs[start.coerceIn(songs.indices)])
        showPlayer()
    }

    override fun openPage(route: String) = navigate(route)

    override fun openTab(kind: HomeKind) = selectTab(kind)

    override fun chooseKind(folder: NasPath, kind: VideoKind?) {
        val previous = container.kinds.choose(folder, kind)
        val name = folder.displayName(container.account.value)
        val text = when (kind) {
            VideoKind.HOME -> "$name staat nu bij Thuisvideo's"
            VideoKind.FILM -> "$name staat nu bij Films en series"
            null -> "$name wordt weer automatisch ingedeeld"
        }
        notifyUndo(text) { container.kinds.choose(folder, previous) }
    }

    override fun showTransfers() = navigate(Routes.TRANSFERS)

    override fun showAccount() = navigate(Routes.ACCOUNT)

    override fun back() {
        navigation.popBackStack()
    }

    private fun navigate(route: String) = navigation.navigate(route) { launchSingleTop = false }
}
