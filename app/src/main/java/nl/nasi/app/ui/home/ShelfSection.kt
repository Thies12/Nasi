package nl.nasi.app.ui.home

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.shell.Routes

/** Een rij mappen met de naam van de map erboven erbij. */
@Composable
fun ShelfSection(
    shelf: FolderShelf,
    kind: HomeKind,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 156.dp,
    titleLines: Int = 2,
) {
    val actions = LocalActions.current
    Column(modifier.padding(top = 16.dp)) {
        ShelfHeader(shelf, kind, titleLines)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(shelf.items, key = { it.path.toUriString() }) { item ->
                ShelfCard(item, kind, Modifier.width(cardWidth)) {
                    actions.openPage(Routes.carousel(item.path, kind, home = shelf.home))
                }
            }
        }
    }
}

/** Bij Film zeg je met lang indrukken of het films of thuisvideo's zijn; niet voor de hele share. */
private fun choosable(folder: NasPath, kind: HomeKind): Boolean = kind == HomeKind.FILM && !folder.isRoot

@Composable
private fun ShelfCard(item: FolderItem, kind: HomeKind, modifier: Modifier, onClick: () -> Unit) {
    if (!choosable(item.path, kind)) {
        FolderCard(item, modifier, onClick = onClick)
        return
    }
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        FolderCard(item, Modifier.fillMaxWidth(), "Films of thuisvideo's", { menu = true }, onClick)
        KindMenu(item.path, menu, { menu = false }, asList = true)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShelfHeader(shelf: FolderShelf, kind: HomeKind, titleLines: Int) {
    val actions = LocalActions.current
    val openAll = { actions.openFolder(shelf.folder) }
    var menu by remember { mutableStateOf(false) }
    val choose = choosable(shelf.folder, kind)
    Box {
        Row(
            Modifier.heightIn(min = 48.dp).combinedClickable(
                onClickLabel = "Alles tonen",
                onClick = openAll,
                onLongClickLabel = "Films of thuisvideo's".takeIf { choose },
                onLongClick = if (choose) ({ menu = true }) else null,
            ).padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                shelf.title,
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                maxLines = titleLines,
                overflow = TextOverflow.Ellipsis,
            )
            FilledIconButton(onClick = openAll) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Alles in ${shelf.title} tonen")
            }
        }
        KindMenu(shelf.folder, menu, { menu = false })
    }
}
