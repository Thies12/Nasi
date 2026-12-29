package nl.nasi.app.ui.browse

import nl.nasi.app.ui.common.rightClick
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.AppActions
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Thumbnail

fun AppActions.follow(target: Target) = when (target) {
    is Target.File -> open(target.entry, target.siblings, target.origin)
    is Target.Page -> openPage(target.route)
    is Target.Folder -> openFolder(target.path)
}

@Composable
private fun shapeOf(item: UiItem): Shape = if (item.round) CircleShape else MaterialTheme.shapes.medium

/** Muziek die in beeld staat krijgt als eerste betere gegevens. */
@Composable
private fun WantTags(item: UiItem) {
    val cover = item.cover ?: return
    if (cover.kind != FileKind.AUDIO) return
    val tags = LocalContainer.current.tags
    LaunchedEffect(cover.path) { tags.want(listOf(cover)) }
}

/** Een regel in een lijst, met "Open map" in het menu. */
@Composable
fun ItemRow(item: UiItem, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val actions = LocalActions.current
    val playing by LocalContainer.current.playingHere.collectAsStateWithLifecycle()
    val current = playing != null && item.cover?.path == playing && item.key.startsWith("song:")
    WantTags(item)
    ListItem(
        headlineContent = {
            Text(
                item.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        },
        supportingContent = item.subtitle?.let { { Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis) } },
        leadingContent = (item.picture ?: item.cover)?.let { { Thumbnail(it, Modifier.size(56.dp).clip(shapeOf(item))) } },
        trailingContent = if (item.folder == null || item.target is Target.Folder) null else ({ ItemMenu(item) }),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier.clickable { onClick?.invoke() ?: actions.follow(item.target) },
    )
}

@Composable
private fun ItemMenu(item: UiItem) {
    val actions = LocalActions.current
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "Meer voor ${item.title}") }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(text = { Text("Open map") }, onClick = {
                open = false
                actions.openFolder(item.folder!!)
            })
            val file = item.target as? Target.File
            if (file != null) {
                DropdownMenuItem(text = { Text("Downloaden") }, onClick = {
                    open = false
                    actions.download(listOf(file.entry))
                })
            }
        }
    }
}

/** Een tegel in een raster of rij. Lang indrukken opent de map. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ItemTile(item: UiItem, ratio: Float, modifier: Modifier = Modifier, titles: Boolean = true) {
    val actions = LocalActions.current
    WantTags(item)
    Column(
        modifier.clip(MaterialTheme.shapes.medium).combinedClickable(
            onClickLabel = item.title,
            onClick = { actions.follow(item.target) },
            onLongClickLabel = "Open map",
            onLongClick = item.folder?.let { folder -> { actions.openFolder(folder) } },
        ).rightClick(item.folder?.let { folder -> { actions.openFolder(folder) } }),
        horizontalAlignment = if (item.round) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(if (item.round) 1f else ratio).clip(shapeOf(item))) {
            // Een poster staat er helemaal in, niet bijgesneden.
            val scale = if (item.picture != null) ContentScale.Fit else ContentScale.Crop
            (item.picture ?: item.cover)?.let { Thumbnail(it, Modifier.fillMaxSize(), scale) }
            item.progress?.let {
                LinearProgressIndicator(
                    progress = { it },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
                    drawStopIndicator = {},
                )
            }
        }
        if (titles) {
            val align = if (item.round) TextAlign.Center else TextAlign.Start
            Text(
                item.title,
                Modifier.padding(start = 2.dp, top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = align,
            )
            item.subtitle?.let {
                Text(
                    it,
                    Modifier.padding(start = 2.dp, bottom = 2.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
