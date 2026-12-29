package nl.nasi.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Zelf zeggen wat er in [folder] staat; dat geldt ook voor alles eronder. Alleen wat iets verandert staat erin.
 * Met [asList] ook "Als lijst".
 */
@Composable
fun KindMenu(folder: NasPath, open: Boolean, onClose: () -> Unit, asList: Boolean = false) {
    val actions = LocalActions.current
    DropdownMenu(open, onClose) {
        fun choose(action: () -> Unit): () -> Unit = {
            onClose()
            action()
        }
        if (asList) DropdownMenuItem(text = { Text("Als lijst") }, onClick = choose { actions.openFolder(folder) })
        kindChoices(folder).forEach { kind ->
            DropdownMenuItem(text = { Text(label(kind)) }, onClick = choose { actions.chooseKind(folder, kind) })
        }
    }
}

/** De keuzes voor [folder] zoals het er nu staat. */
@Composable
private fun kindChoices(folder: NasPath): List<VideoKind?> {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val chosen by container.kinds.choices.collectAsStateWithLifecycle()
    val catalog = library.catalog
    return remember(catalog, folder, chosen) { kindChoices(catalog, folder, folder in chosen) }
}

private fun label(kind: VideoKind?): String = when (kind) {
    VideoKind.HOME -> "Dit zijn thuisvideo's"
    VideoKind.FILM -> "Dit zijn films"
    null -> "Automatisch bepalen"
}

/** De zichtbare knop voor [KindMenu] in een geopende map. */
@Composable
fun KindMenuButton(folder: NasPath, tint: Color = LocalContentColor.current) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Rounded.MoreVert, "Films of thuisvideo's", tint = tint)
        }
        KindMenu(folder, open, { open = false })
    }
}
