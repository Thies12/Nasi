package nl.nasi.app.ui.viewer

import nl.nasi.app.ui.common.mouseWheel
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import coil3.compose.LocalPlatformContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.size.Size
import nl.nasi.app.data.media.QuickThumb
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.ErrorMessage

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f
private const val WHEEL_STEP = 1.2f

/** Een foto die je met twee vingers of dubbel tikken kunt vergroten. */
@Composable
fun ZoomableImage(photo: NasEntry, isShown: Boolean, onTap: () -> Unit, onZoomed: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember(photo) { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
    val context = LocalPlatformContext.current
    // Zonder overvloeien: het voorproefje verdwijnt pas als het origineel er helemaal staat.
    val request = remember(photo, attempt) {
        ImageRequest.Builder(context).data(photo).size(Size(2560, 2560)).crossfade(false).build()
    }

    fun apply(newScale: Float, newOffset: Offset, width: Int, height: Int) {
        scale = newScale.coerceIn(1f, MAX_ZOOM)
        val maxX = width * (scale - 1) / 2
        val maxY = height * (scale - 1) / 2
        offset = Offset(newOffset.x.coerceIn(-maxX, maxX), newOffset.y.coerceIn(-maxY, maxY))
    }
    LaunchedEffect(isShown) {
        if (!isShown) {
            scale = 1f
            offset = Offset.Zero
        }
    }
    LaunchedEffect(isShown, scale > 1f) { if (isShown) onZoomed(scale > 1f) }

    Box(
        Modifier
            .fillMaxSize()
            .mouseWheel(Unit) { delta, at, width, height ->
                val next = (scale * if (delta < 0) WHEEL_STEP else 1 / WHEEL_STEP).coerceIn(1f, MAX_ZOOM)
                val from = at - Offset(width / 2f, height / 2f)
                apply(next, from - (from - offset) * (next / scale), width, height)
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { point ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        if (scale > 1f) {
                            apply(1f, Offset.Zero, size.width, size.height)
                        } else {
                            apply(DOUBLE_TAP_ZOOM, (center - point) * (DOUBLE_TAP_ZOOM - 1), size.width, size.height)
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        // Niet vergroot en met één vinger: dan is vegen voor de volgende foto.
                        if (scale > 1f || event.changes.size > 1) {
                            apply(scale * event.calculateZoom(), offset + event.calculatePan(), size.width, size.height)
                            event.changes.filter { it.positionChanged() }.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val zoomed = Modifier.fillMaxSize().graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = offset.x
            translationY = offset.y
        }
        if (state !is AsyncImagePainter.State.Success && state !is AsyncImagePainter.State.Error) {
            AsyncImage(QuickThumb(photo), contentDescription = null, zoomed, contentScale = ContentScale.Fit)
        }
        AsyncImage(
            model = request,
            contentDescription = photo.name,
            modifier = zoomed,
            contentScale = ContentScale.Fit,
            onState = { state = it },
        )
        when (state) {
            is AsyncImagePainter.State.Loading ->
                CircularProgressIndicator(Modifier.size(28.dp), color = Color.White.copy(alpha = 0.7f), strokeWidth = 2.dp)
            is AsyncImagePainter.State.Error -> ErrorMessage("Deze foto kon niet geladen worden.") { attempt++ }
            else -> Unit
        }
    }
}
