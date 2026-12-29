package nl.nasi.app.ui.open

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.home.FolderItem
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.homeShelves
import nl.nasi.app.ui.home.songsIn

/** [files] is null zolang er geladen wordt. */
data class FolderContents(
    val title: String,
    val files: List<NasEntry>? = null,
    val error: String? = null,
    val retry: () -> Unit = {},
)

private class Lookup(val item: FolderItem?)

private class Listed(val files: List<NasEntry>? = null, val error: String? = null)

/** Wat er in de map zit: uit de index, en anders rechtstreeks van de NAS. [home] kiest bij Film de helft. */
@Composable
fun folderContents(folder: NasPath, kind: HomeKind, home: Boolean = false): FolderContents {
    val container = LocalContainer.current
    val account by container.account.collectAsStateWithLifecycle()
    val library by container.library.collectAsStateWithLifecycle()
    val catalog = library.catalog
    val name = folder.displayName(account)
    if (kind == HomeKind.MUSIC) {
        val songs = remember(folder, catalog) { songsIn(catalog, folder) }
        if (songs.isNotEmpty()) return FolderContents(name, songs)
    }
    val found = computed("open:${folder.toUriString()}:$kind:$home", catalog) {
        fun find(half: Boolean) = homeShelves(catalog, folder.share, kind, half).asSequence()
            .flatMap { it.items.asSequence() }.firstOrNull { it.path == folder }
        // Is de map net naar de andere helft verplaatst, dan blijft hij hier gewoon open.
        Lookup(find(home) ?: if (kind == HomeKind.FILM) find(!home) else null)
    } ?: return FolderContents(name)
    found.item?.let { return FolderContents(it.title, it.files) }

    var attempt by remember { mutableIntStateOf(0) }
    val listed by produceState(Listed(), folder, kind, attempt) {
        value = Listed()
        value = try {
            Listed(files = withContext(Dispatchers.IO) { container.requireClient().list(folder).filter { fits(it, kind) } })
        } catch (error: NasException) {
            Listed(error = error.message.orEmpty())
        }
    }
    return FolderContents(name, listed.files, listed.error) { attempt++ }
}

private fun fits(entry: NasEntry, kind: HomeKind): Boolean = !entry.isFolder && when (kind) {
    HomeKind.MUSIC -> entry.kind == FileKind.AUDIO
    HomeKind.FILM -> entry.kind == FileKind.VIDEO
    HomeKind.PHOTOS -> entry.kind == FileKind.IMAGE || entry.kind == FileKind.VIDEO
    HomeKind.FILES -> true
}
