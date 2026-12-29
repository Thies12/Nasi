package nl.nasi.app.ui.film

import nl.nasi.app.ui.common.rightClick
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.follow
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.home.VideoKindMenu
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.thinBorder

/**
 * Een film of serie als poster; zonder poster een beeld uit de video met de titel erop. [videos] zijn de
 * bestanden erachter, voor het menu bij lang indrukken.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PosterCell(item: UiItem, videos: List<NasEntry>, modifier: Modifier = Modifier) {
    val actions = LocalActions.current
    var menu by remember { mutableStateOf(false) }
    Box(
        modifier.aspectRatio(2f / 3f).clip(MaterialTheme.shapes.medium)
            .border(thinBorder(), MaterialTheme.shapes.medium)
            .combinedClickable(
                onClickLabel = "Openen",
                onClick = { actions.follow(item.target) },
                onLongClickLabel = "Meer",
                onLongClick = { menu = true },
            )
            .rightClick { menu = true }
            .semantics { contentDescription = item.title },
    ) {
        val picture = item.picture ?: item.cover
        if (picture != null) Thumbnail(picture, Modifier.fillMaxSize())
        if (item.picture == null) {
            Text(
                item.title,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Retro.Ink.copy(alpha = 0.85f))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                color = Retro.Cream,
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
        VideoKindMenu(videos, VideoKind.FILM, menu, { menu = false }, item.folder)
    }
}
