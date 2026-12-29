package nl.nasi.app.ui.home

import androidx.compose.foundation.lazy.rememberLazyListState
import nl.nasi.app.ui.common.RowArrows
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.shell.Routes

/** Een rij mappen met de naam van de map erboven erbij. */
@Composable
fun ShelfSection(shelf: FolderShelf, modifier: Modifier = Modifier, cardWidth: Dp = 156.dp, titleLines: Int = 2) {
    val actions = LocalActions.current
    Column(modifier.padding(top = 16.dp)) {
        ShelfHeader(shelf, titleLines)
        val row = rememberLazyListState()
        RowArrows(row) {
            LazyRow(
                state = row,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(shelf.items, key = { it.path.toUriString() }) { item ->
                    FolderCard(item, Modifier.width(cardWidth)) {
                        actions.openPage(Routes.carousel(item.path, HomeKind.MUSIC))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfHeader(shelf: FolderShelf, titleLines: Int) {
    val actions = LocalActions.current
    val openAll = { actions.openFolder(shelf.folder) }
    Row(
        Modifier.heightIn(min = 48.dp).clickable(onClickLabel = "Alles tonen", onClick = openAll)
            .padding(start = 16.dp, end = 12.dp),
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
}
