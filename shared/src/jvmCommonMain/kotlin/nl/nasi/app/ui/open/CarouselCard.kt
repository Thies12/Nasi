package nl.nasi.app.ui.open

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil3.compose.LocalPlatformContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import nl.nasi.app.data.media.LARGE_THUMB
import nl.nasi.app.data.media.QuickThumb
import nl.nasi.app.data.media.Thumb
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.theme.Retro

private val SHAPE = RoundedCornerShape(12.dp)

/** Een bestand groot in de carrousel: hoes, filmbeeld, foto of vel papier. */
@Composable
fun CarouselCard(
    entry: NasEntry,
    label: String,
    onClickLabel: String,
    modifier: Modifier = Modifier,
    poster: NasEntry? = null,
    onClick: () -> Unit,
) {
    val card = Modifier
        .clip(SHAPE)
        .border(1.dp, Retro.Ink.copy(alpha = 0.4f), SHAPE)
        .clickable(onClickLabel = onClickLabel, onClick = onClick)
        .semantics { contentDescription = entry.name }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (entry.kind) {
            FileKind.AUDIO -> Thumbnail(entry, Modifier.aspectRatio(1f).then(card))
            // Met een poster staat de video rechtop.
            FileKind.VIDEO -> if (poster != null) {
                Thumbnail(poster, Modifier.aspectRatio(2f / 3f).then(card))
            } else {
                Thumbnail(entry, Modifier.aspectRatio(16f / 9f).then(card))
            }
            FileKind.IMAGE -> Photo(entry, card)
            else -> Paper(entry, label, card)
        }
    }
}

/** Een foto in zijn eigen verhouding: eerst het voorproefje, daarna de grote miniatuur. */
@Composable
private fun Photo(entry: NasEntry, card: Modifier) {
    var ratio by remember(entry) { mutableFloatStateOf(1f) }
    var sharp by remember(entry) { mutableStateOf(false) }
    val context = LocalPlatformContext.current
    val large = remember(entry) { ImageRequest.Builder(context).data(Thumb(entry)).size(LARGE_THUMB).build() }

    fun measure(state: AsyncImagePainter.State) {
        val image = (state as? AsyncImagePainter.State.Success)?.result?.image ?: return
        if (image.width > 0 && image.height > 0) ratio = image.width.toFloat() / image.height
    }
    Box(Modifier.aspectRatio(ratio).then(card).background(Retro.Cream)) {
        AsyncImage(
            QuickThumb(entry),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            onState = { if (!sharp) measure(it) },
        )
        AsyncImage(
            large,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            onState = {
                if (it is AsyncImagePainter.State.Success) sharp = true
                measure(it)
            },
        )
    }
}

@Composable
private fun Paper(entry: NasEntry, label: String, card: Modifier) {
    Column(
        Modifier.aspectRatio(0.72f).then(card).background(Color.White).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(label, color = Retro.Terracotta, style = MaterialTheme.typography.displayMedium, maxLines = 1)
        Text(entry.name, color = Retro.Ink, textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}
