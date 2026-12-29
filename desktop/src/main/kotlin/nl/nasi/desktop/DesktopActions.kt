package nl.nasi.desktop

import androidx.navigation.NavHostController
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.AppActions
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.shell.Routes
import nl.nasi.desktop.mpv.Mpv

/** Formaten die de fotokijker zelf kan tonen; de rest gaat naar een programma van Windows. */
private val VIEWABLE = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp")

/** Beslist wat er gebeurt als je ergens op klikt. */
class DesktopActions(
    private val container: DesktopContainer,
    private val navigation: NavHostController,
    override val openMenu: (() -> Unit)?,
    override val openSearch: (() -> Unit)?,
    private val selectTab: (HomeKind) -> Unit,
    private val showPlayer: () -> Unit,
    private val notify: (String) -> Unit,
    private val notifyUndo: (String, () -> Unit) -> Unit,
) : AppActions {

    override fun open(entry: NasEntry, siblings: List<NasEntry>, origin: Origin) {
        if (entry.isFolder) return openFolder(entry.path)
        container.progressStore.addRecent(entry)
        val viewable = entry.name.substringAfterLast('.').lowercase() in VIEWABLE
        when {
            entry.kind == FileKind.IMAGE && viewable -> navigate(Routes.viewer(entry.path, origin))
            entry.kind == FileKind.VIDEO && Mpv.available -> navigate(Routes.video(entry.path))
            entry.kind == FileKind.AUDIO && Mpv.available -> {
                val songs = siblings.filter { it.kind == FileKind.AUDIO }.ifEmpty { listOf(entry) }
                playMusic(songs, songs.indexOfFirst { it.path == entry.path }.coerceAtLeast(0), false)
            }
            else -> container.opener.open(entry)
        }
    }

    override fun openFolder(path: NasPath) = navigate(Routes.folder(path))

    override fun download(entries: List<NasEntry>) {
        val files = entries.filterNot { it.isFolder }
        if (files.isEmpty()) return
        container.transferManager.enqueueDownloads(files)
        notify(if (files.size == 1) "Downloaden naar Downloads\\Nasi" else "${files.size} downloads gestart")
    }

    override fun playMusic(songs: List<NasEntry>, start: Int, shuffle: Boolean) {
        if (songs.isEmpty()) return
        val song = songs[start.coerceIn(songs.indices)]
        container.progressStore.addRecent(song)
        if (!Mpv.available) {
            // Zonder eigen speler naar die van Windows.
            container.opener.open(if (shuffle) songs.random() else song)
            return
        }
        container.music.play(songs, start, shuffle)
        showPlayer()
    }

    override fun openPage(route: String) = navigate(route)

    override fun openTab(kind: HomeKind) = selectTab(kind)

    override fun chooseKind(paths: List<NasPath>, kind: VideoKind?) {
        val previous = paths.map { it to container.kinds.choose(it, kind) }
        val one = paths.size == 1
        val name = paths.joinToString(" en ") { described(it) }
        val text = when (kind) {
            VideoKind.HOME -> "$name ${if (one) "staat" else "staan"} nu bij Foto's"
            VideoKind.FILM -> "$name ${if (one) "staat" else "staan"} nu bij Film"
            null -> "$name ${if (one) "wordt" else "worden"} weer automatisch ingedeeld"
        }
        notifyUndo(text) { previous.forEach { (path, before) -> container.kinds.choose(path, before) } }
    }

    private fun described(path: NasPath): String =
        if (!path.isRoot && FileKind.fromName(path.name) == FileKind.VIDEO) path.name.substringBeforeLast('.')
        else "Map ${path.displayName(container.account.value)}"

    override fun showTransfers() = navigate(Routes.TRANSFERS)

    override fun showAccount() = navigate(Routes.ACCOUNT)

    override fun back() {
        navigation.popBackStack()
    }

    private fun navigate(route: String) = navigation.navigate(route) { launchSingleTop = false }
}
