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
import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.library.filmEntries
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NaturalOrder
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.songsIn

/** [files] is null zolang er geladen wordt. */
data class FolderContents(
    val title: String,
    val files: List<NasEntry>? = null,
    val error: String? = null,
    val retry: () -> Unit = {},
)

private class Listed(val files: List<NasEntry>? = null, val error: String? = null)

/** Wat de index van deze map kent. Bij Film de films; zijn die net verhuisd, dan blijven de video's staan. */
private fun indexed(catalog: Catalog, folder: NasPath, kind: HomeKind): List<NasEntry> {
    if (kind == HomeKind.MUSIC) return songsIn(catalog, folder)
    fun List<NasEntry>.here() = filter { it.path.parent == folder }
    return filmEntries(catalog).here().ifEmpty { catalog.homeVideos.map { it.entry }.here() }
        .sortedWith(compareBy(NaturalOrder) { it.name })
}

/** Wat er in de map zit: uit de index, en anders rechtstreeks van de NAS. */
@Composable
fun folderContents(folder: NasPath, kind: HomeKind): FolderContents {
    val container = LocalContainer.current
    val account by container.account.collectAsStateWithLifecycle()
    val library by container.library.collectAsStateWithLifecycle()
    val catalog = library.catalog
    val name = folder.displayName(account)
    val known = remember(folder, kind, catalog) { indexed(catalog, folder, kind) }
    if (known.isNotEmpty()) return FolderContents(name, known)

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

private fun fits(entry: NasEntry, kind: HomeKind): Boolean =
    entry.kind == if (kind == HomeKind.MUSIC) FileKind.AUDIO else FileKind.VIDEO
