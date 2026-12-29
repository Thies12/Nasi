package nl.nasi.app.ui.rack

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.LocalPlatformContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import nl.nasi.app.data.media.Thumb
import nl.nasi.app.data.media.warmOrder
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.theme.Tint

/** Zoveel plekken verder begint het klaarzetten opnieuw vanaf waar je nu bent. */
private const val FAR_MOVE = 8

/** Zoveel doosjes aan elke kant krijgen alvast hun scherpe hoes. */
private const val SHARP_EACH_SIDE = 20
private const val IDLE_MS = 500L

/** De voorkant van een doosje: een naamkaartje, daarop het voorproefje en daarop de scherpe hoes. */
@Composable
internal fun RackCover(item: RackItem, tint: Tint, width: Float, modifier: Modifier = Modifier) {
    Box(modifier) {
        NameCard(item.title, item.subtitle, tint, width)
        item.cover?.takeIf { it.kind.isMedia }?.let { Picture(it) }
    }
}

/** Zonder hoes, of zolang die er niet is. De letters groeien mee met het doosje: het is een plaatje. */
@Composable
internal fun NameCard(title: String, subtitle: String, tint: Tint, width: Float) {
    val (big, small) = with(LocalDensity.current) { (width * 0.11f).toSp() to (width * 0.075f).toSp() }
    Column(
        Modifier
            .fillMaxSize()
            .background(tint.base)
            .padding(8.dp)
            .border(2.dp, tint.second)
            .padding(8.dp)
            // Het rek zegt zelf al wat dit is.
            .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            color = tint.on,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            fontSize = big,
            lineHeight = big * 1.2f,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Box(Modifier.fillMaxWidth(0.4f).height(3.dp).background(tint.second))
        if (subtitle.isNotEmpty()) {
            Text(
                subtitle,
                color = tint.on,
                fontSize = small,
                lineHeight = small * 1.3f,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun Picture(cover: NasEntry) {
    val context = LocalPlatformContext.current
    val previews = LocalContainer.current.coverPreviews
    val preview by remember(cover) { previews.preview(cover) }
    preview?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    // Eenmaal gekozen: staat er al een voorproefje, dan niet vervagen, anders knippert het.
    val request = remember(cover) { ImageRequest.Builder(context).data(Thumb(cover)).crossfade(preview == null).build() }
    AsyncImage(request, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

/** Zet zolang het rek in beeld is de hoezen rondom alvast klaar, de dichtstbijzijnde eerst. */
@Composable
internal fun WarmCovers(items: List<RackItem>, position: Animatable<Float, AnimationVector1D>, geometry: RackGeometry) {
    val previews = LocalContainer.current.coverPreviews
    val owner = LocalLifecycleOwner.current
    val covers = remember(items) { items.map { it.cover } }
    val loops = places(items.size).first < 0
    LaunchedEffect(covers, position, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var anchor: Int? = null
            snapshotFlow { position.value.roundToInt() }
                .map { at -> anchor?.takeIf { abs(at - it) <= FAR_MOVE } ?: at.also { anchor = it } }
                .distinctUntilChanged()
                .collectLatest { previews.warm(covers, it, loops) }
        }
    }
    LaunchedEffect(covers, position, owner, geometry) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { position.value.roundToInt() }.collectLatest { at ->
                delay(IDLE_MS)
                for (index in warmOrder(at, covers.size, loops).take(SHARP_EACH_SIDE * 2 + 1)) {
                    covers[index]?.let { previews.sharpen(it, geometry.width.toInt(), geometry.height.toInt()) }
                }
            }
        }
    }
}
