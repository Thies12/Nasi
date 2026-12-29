package nl.nasi.app.ui.folder

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import nl.nasi.app.ui.common.WithScrollbar
import nl.nasi.app.ui.common.rightClick
import androidx.compose.ui.unit.Dp
import nl.nasi.app.ui.common.isWide
import androidx.compose.foundation.layout.BoxWithConstraints
import nl.nasi.app.ui.home.EmptyFolder
import nl.nasi.app.ui.theme.tintFor
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.PosterCard
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.common.formatDate
import nl.nasi.app.ui.common.formatSize

/** Wat er met een regel kan gebeuren. */
data class EntryEvents(
    val onClick: (NasEntry) -> Unit,
    val onLongClick: (NasEntry) -> Unit,
    val onOpen: (NasEntry) -> Unit,
    val onDownload: (NasEntry) -> Unit,
    val onDetails: (NasEntry) -> Unit,
)

private fun NasEntry.summary(): String = if (isFolder) "Map" else "${formatSize(size)} · ${formatDate(modified)}"

@Composable
fun FolderGrid(entries: List<NasEntry>, selected: Set<NasPath>, events: EntryEvents) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Grid(if (isWide(maxWidth, maxHeight)) 180.dp else 150.dp, entries, selected, events)
    }
}

@Composable
private fun Grid(tile: Dp, entries: List<NasEntry>, selected: Set<NasPath>, events: EntryEvents) {
    val grid = rememberLazyGridState()
    WithScrollbar(grid) { place ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(tile),
            state = grid,
            modifier = place.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(entries, key = { it.path.path }) { entry ->
                PosterCard(
                    entry = entry,
                    ratio = 4f / 3f,
                    onClick = { events.onClick(entry) },
                    onLongClick = { events.onLongClick(entry) },
                    isSelected = entry.path in selected,
                    subtitle = entry.summary(),
                    picture = { GridPicture(entry, it) },
                ) {
                    if (entry.kind == FileKind.VIDEO) {
                        Box(Modifier.fillMaxSize(), Alignment.Center) {
                            // Donker rondje erachter: ook op een licht vlak zonder plaatje goed te zien.
                            Icon(
                                Icons.Rounded.PlayCircle,
                                null,
                                Modifier.size(44.dp).drawBehind { drawCircle(Color.Black.copy(alpha = 0.55f), 18.dp.toPx()) },
                                tint = Color.White,
                            )
                        }
                    }
                    if (!entry.isFolder && selected.isEmpty()) {
                        Box(Modifier.fillMaxSize(), Alignment.BottomEnd) {
                            EntryMenu(
                                entry,
                                { events.onOpen(entry) },
                                { events.onDownload(entry) },
                                { events.onDetails(entry) },
                                // Kleine zichtbare cirkel; het raakvlak blijft 48 dp.
                                Modifier.drawBehind { drawCircle(Color.Black.copy(alpha = 0.55f), 16.dp.toPx()) },
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Een map is een gekleurde map, een bestand houdt zijn voorbeeld. */
@Composable
private fun GridPicture(entry: NasEntry, modifier: Modifier) {
    if (entry.isFolder) EmptyFolder(tintFor(entry.path), modifier.padding(2.dp)) else Thumbnail(entry, modifier)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderList(entries: List<NasEntry>, selected: Set<NasPath>, events: EntryEvents) {
    val rows = rememberLazyListState()
    WithScrollbar(rows) { place ->
        LazyColumn(place.fillMaxSize(), state = rows, contentPadding = PaddingValues(bottom = 96.dp)) {
            items(entries, key = { it.path.path }) { entry ->
                val isSelected = entry.path in selected
                ListItem(
                    headlineContent = { Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(entry.summary()) },
                    leadingContent = {
                        if (isSelected) {
                            Box(Modifier.size(56.dp), Alignment.Center) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                            }
                        } else {
                            Thumbnail(entry, Modifier.size(56.dp).clip(MaterialTheme.shapes.small))
                        }
                    },
                    trailingContent = if (selected.isNotEmpty()) null else ({
                        EntryMenu(entry, { events.onOpen(entry) }, { events.onDownload(entry) }, { events.onDetails(entry) })
                    }),
                    colors = ListItemDefaults.colors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                    ),
                    modifier = Modifier
                        .combinedClickable(onClick = { events.onClick(entry) }, onLongClick = { events.onLongClick(entry) })
                        .rightClick { events.onLongClick(entry) }
                        .semantics { if (isSelected) this.selected = true },
                )
            }
        }
    }
}
