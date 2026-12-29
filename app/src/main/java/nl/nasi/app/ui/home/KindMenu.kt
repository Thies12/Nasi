package nl.nasi.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.library.kindTarget
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.displayName

/**
 * Bij een film, serie of eigen video: zeggen dat het de andere soort is. [current] is wat het nu is. Gaat er
 * meer mee dan wat is aangewezen, dan staat dat erbij. Met [folder] ook "Open map".
 */
@Composable
fun VideoKindMenu(videos: List<NasEntry>, current: VideoKind, open: Boolean, onClose: () -> Unit, folder: NasPath? = null) {
    if (!open) return
    val container = LocalContainer.current
    val actions = LocalActions.current
    val library by container.library.collectAsStateWithLifecycle()
    val chosen by container.kinds.choices.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val target = remember(videos, library, chosen) { kindTarget(library.catalog, videos, chosen.keys) }
    val other = if (current == VideoKind.HOME) VideoKind.FILM else VideoKind.HOME
    DropdownMenu(true, onClose) {
        fun choose(action: () -> Unit): () -> Unit = {
            onClose()
            action()
        }
        DropdownMenuItem(
            text = {
                Column {
                    Text(if (other == VideoKind.HOME) "Dit is een eigen video" else "Dit is een film")
                    if (target.others > 0) {
                        val names = target.paths.joinToString(" en ") { it.displayName(account) }
                        Text(
                            "Geldt voor de hele map $names (${target.others + videos.size} video's)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            onClick = choose { actions.chooseKind(target.paths, other) },
        )
        if (target.paths.any { it in chosen }) {
            DropdownMenuItem(text = { Text(label(null)) }, onClick = choose { actions.chooseKind(target.paths, null) })
        }
        if (folder != null) DropdownMenuItem(text = { Text("Open map") }, onClick = choose { actions.openFolder(folder) })
    }
}

/** De keuzes voor [folder] zoals het er nu staat. */
@Composable
private fun folderChoices(folder: NasPath): List<VideoKind?> {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val chosen by container.kinds.choices.collectAsStateWithLifecycle()
    val catalog = library.catalog
    return remember(catalog, folder, chosen) { kindChoices(catalog, folder, folder in chosen) }
}

private fun label(kind: VideoKind?): String = when (kind) {
    VideoKind.HOME -> "Dit zijn eigen video's"
    VideoKind.FILM -> "Dit zijn films"
    null -> "Automatisch bepalen"
}

/** De knop in een geopende map: alles in [folder] en eronder films of eigen video's. */
@Composable
fun KindMenuButton(folder: NasPath, tint: Color = LocalContentColor.current) {
    var open by remember { mutableStateOf(false) }
    val actions = LocalActions.current
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Rounded.MoreVert, "Films of eigen video's", tint = tint)
        }
        DropdownMenu(open, { open = false }) {
            folderChoices(folder).forEach { kind ->
                DropdownMenuItem(text = { Text(label(kind)) }, onClick = {
                    open = false
                    actions.chooseKind(listOf(folder), kind)
                })
            }
        }
    }
}
