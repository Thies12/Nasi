package nl.nasi.app.ui.document

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private const val MAX_ZOOM = 4f
private const val MAX_RENDER_WIDTH = 2048

/** Alle pagina's onder elkaar; met twee vingers vergroten. */
@Composable
fun PdfView(pages: PdfPages, modifier: Modifier = Modifier) {
    val list = rememberLazyListState()
    val sideways = rememberScrollState()
    var zoom by remember { mutableFloatStateOf(1f) }
    val current by remember(pages) {
        derivedStateOf {
            val atEnd = list.firstVisibleItemIndex > 0 && !list.canScrollForward
            if (atEnd) pages.count else list.firstVisibleItemIndex + 1
        }
    }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = maxWidth
        // Vergroot tekenen we scherper, in twee stappen zodat knijpen niet steeds opnieuw tekent.
        val sharpness = if (zoom > 1.5f) 2 else 1
        val pixels = with(LocalDensity.current) { width.roundToPx() }
        val renderWidth = (pixels * sharpness).coerceIn(1, MAX_RENDER_WIDTH)
        Box(
            Modifier
                .fillMaxSize()
                .pinch { factor -> zoom = (zoom * factor).coerceIn(1f, MAX_ZOOM) }
                .horizontalScroll(sideways),
        ) {
            LazyColumn(
                Modifier.width(width * zoom).fillMaxHeight(),
                state = list,
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(pages.count) { page -> PdfPage(pages, page, renderWidth) }
            }
        }
        Surface(
            Modifier.align(Alignment.BottomCenter).padding(12.dp),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.inverseSurface,
        ) {
            Text("$current van ${pages.count}", Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
        }
    }
}

/** Twee vingers zijn voor vergroten; een vinger blijft scrollen. */
private fun Modifier.pinch(onZoom: (Float) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.count { it.pressed } > 1) {
                onZoom(event.calculateZoom())
                event.changes.forEach { it.consume() }
            }
        } while (event.changes.any { it.pressed })
    }
}

@Composable
private fun PdfPage(pages: PdfPages, page: Int, width: Int) {
    val result by produceState<Result<Bitmap?>?>(null, pages, page, width) {
        value = Result.success(pages.render(page, width))
    }
    val bitmap = result?.getOrNull()
    val ratio = if (bitmap == null) pages.ratio else bitmap.width.toFloat() / bitmap.height
    Box(Modifier.fillMaxWidth().aspectRatio(ratio).background(Color.White), contentAlignment = Alignment.Center) {
        when {
            bitmap != null -> Image(
                bitmap.asImageBitmap(),
                "Pagina ${page + 1}",
                Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
            result == null -> CircularProgressIndicator()
            else -> Text("Deze pagina kan niet getoond worden.", color = Color.Black)
        }
    }
}
