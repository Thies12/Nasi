package nl.nasi.app.ui.gallery

import nl.nasi.app.ui.common.rightClick
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.browse.ListLayout
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.follow
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.common.formatDate
import nl.nasi.app.ui.home.VideoKindMenu

/** Tegels tegen elkaar aan: drie naast elkaar op een telefoon, meer op een breed scherm. */
internal val PHOTO_GRID = ListLayout(tile = 104.dp, titles = false, edge = 0.dp, gap = 2.dp)

/** Een vierkante foto of video zonder naam. Lang indrukken opent de map; bij een video een menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PhotoCell(item: UiItem, modifier: Modifier = Modifier) {
    val actions = LocalActions.current
    val entry = item.cover ?: return
    val video = entry.kind == FileKind.VIDEO
    val description = (if (video) "Video van " else "Foto van ") + formatDate(item.added)
    var menu by remember { mutableStateOf(false) }
    val long: (() -> Unit)? = if (video) ({ menu = true }) else item.folder?.let { folder -> { actions.openFolder(folder) } }
    Box(
        modifier.aspectRatio(1f)
            .combinedClickable(
                onClickLabel = if (video) "Afspelen" else "Openen",
                onClick = { actions.follow(item.target) },
                onLongClickLabel = if (video) "Meer" else "Open map",
                onLongClick = long,
            )
            .rightClick(long)
            .semantics { contentDescription = description },
    ) {
        Thumbnail(entry, Modifier.fillMaxSize())
        if (video) {
            PlayMark(Modifier.align(Alignment.BottomEnd))
            VideoKindMenu(listOf(entry), VideoKind.HOME, menu, { menu = false }, item.folder)
        }
    }
}

@Composable
private fun PlayMark(modifier: Modifier) {
    Icon(
        Icons.Rounded.PlayArrow,
        null,
        modifier.padding(6.dp).size(24.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(3.dp),
        tint = Color.White,
    )
}
