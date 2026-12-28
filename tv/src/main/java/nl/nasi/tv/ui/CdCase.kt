package nl.nasi.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import coil3.compose.AsyncImage
import nl.nasi.tv.TvUi

// Dezelfde maten als het doosje in de telefoon-app.
private const val SKEW = 0.22f
private const val SPINE = 0.09f
private const val SHADOW_ROOM = 0.12f
private const val TURN_NANOS = 6_000_000_000f

/**
 * Een schuin cd-doosje met de schijf rechts eruit. De lagen staan stil; alleen de schijf draait, als eigen laag,
 * zodat er per beeld niets opnieuw getekend hoeft te worden.
 */
@Composable
fun CdCase(ui: TvUi, images: ImageLoader, width: Dp, base: Color, on: Color, second: Color) {
    Box(Modifier.requiredSize(width * 1.31f, width * 1.32f)) {
        Box(
            Modifier.offset(width * SPINE, width * 0.07f).requiredSize(width).drawWithContent {
                drawIntoCanvas {
                    it.save()
                    it.skew(0f, SKEW)
                    drawContent()
                    it.restore()
                }
            },
        ) {
            // Ruimer dan het doosje: een bewaarde laag knipt af op zijn eigen maat.
            Canvas(Modifier.requiredSize(width * (1 + SHADOW_ROOM * 2)).graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
                inset(width.toPx() * SHADOW_ROOM) { shadow() }
            }
            Disc(ui.playing, width, base)
            Canvas(Modifier.fillMaxSize().graphicsLayer {}) { spine(second) }
            Front(ui, images, width, base, on)
            Canvas(Modifier.fillMaxSize().graphicsLayer {}) {
                hinge()
                gloss()
            }
        }
    }
}

@Composable
private fun Disc(playing: Boolean, width: Dp, label: Color) {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        var last = 0L
        while (playing) {
            withFrameNanos { now ->
                if (last != 0L) angle.floatValue = (angle.floatValue + 360f * (now - last) / TURN_NANOS) % 360f
                last = now
            }
        }
    }
    // Spelend steekt hij uit, anders schuift hij het doosje in.
    val out by animateFloatAsState(if (playing) 0f else -0.23f, tween(1000), label = "schijf")
    val size = width * 0.92f
    Canvas(
        Modifier.offset(width * 0.30f, width * 0.04f).requiredSize(size).graphicsLayer {
            // Eén keer getekend; per beeld draait alleen het plaatje.
            compositingStrategy = CompositingStrategy.Offscreen
            translationX = out * this.size.width
            rotationZ = angle.floatValue
        },
    ) { silverDisc(label) }
}

/** Zachte kleuren rondom: daaraan zie je dat de schijf draait. */
private val SHINE = arrayOf(
    0f to Color(0xFFE6E6E2), 0.08f to Color(0xFFCFD6DC), 0.14f to Color(0xFFE9D3C0), 0.20f to Color(0xFFD8DCDC),
    0.34f to Color(0xFFEFEFEC), 0.48f to Color(0xFFC9CED0), 0.58f to Color(0xFFCBDBE2), 0.64f to Color(0xFFDFCBD6),
    0.72f to Color(0xFFDCDEDA), 0.84f to Color(0xFFF1F1EE), 1f to Color(0xFFE6E6E2),
)

private fun DrawScope.silverDisc(label: Color) {
    val radius = size.minDimension / 2
    translate(center.x, center.y) { drawCircle(Brush.sweepGradient(*SHINE, center = Offset.Zero), radius, Offset.Zero) }
    drawCircle(Ink.copy(alpha = 0.25f), radius, style = Stroke(1.dp.toPx()))
    drawCircle(Color(0xFFCFD0CC), radius * 0.24f)
    drawCircle(label, radius * 0.09f)
    drawCircle(Color(0xFFF0F0EC), radius * 0.063f)
}

/** Zachte schaduw uit doorzichtige lagen; vervagen is te zwaar voor de tv. */
private fun DrawScope.shadow() {
    val layers = 16
    val reach = size.width * 0.07f
    for (layer in 1..layers) {
        val grow = reach * layer / layers
        drawRoundRect(
            Color.Black.copy(alpha = 0.36f / layers),
            Offset(-grow, reach * 0.4f - grow),
            Size(size.width + grow * 2, size.height + grow * 2),
            CornerRadius(grow),
        )
    }
}

private fun DrawScope.spine(color: Color) {
    val depth = size.width * SPINE
    val path = Path().apply {
        moveTo(0f, 0f)
        lineTo(-depth, -depth * 0.5f)
        lineTo(-depth, size.height - depth * 0.5f)
        lineTo(0f, size.height)
        close()
    }
    drawPath(path, color)
    drawPath(path, Color.White.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
}

/** Hoes; zolang die er niet is staan artiest en album op het doosje. */
@Composable
private fun Front(ui: TvUi, images: ImageLoader, width: Dp, base: Color, on: Color) {
    Box(Modifier.fillMaxSize().clipToBounds().background(base)) {
        Column(
            Modifier.fillMaxSize().padding(start = width * 0.15f, end = width * 0.06f),
            Arrangement.Center,
            Alignment.CenterHorizontally,
        ) {
            val big = width.value * 0.11f
            val small = width.value * 0.065f
            val vh = LocalVh.current.value
            BasicText(
                ui.artist.ifEmpty { ui.title },
                style = title(big / vh, on).copy(textAlign = TextAlign.Center),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                ui.album.ifEmpty { ui.title },
                Modifier.padding(top = width * 0.04f),
                body(small / vh, on).copy(textAlign = TextAlign.Center),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AsyncImage(ui.cover, null, images, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

private fun DrawScope.hinge() {
    val width = size.width * SPINE
    drawRect(Ink, size = Size(width, size.height))
    val rib = Cream.copy(alpha = 0.45f)
    for (place in listOf(0.12f, 0.17f, 0.22f, 0.78f, 0.83f, 0.88f)) {
        val y = size.height * place
        drawLine(rib, Offset(width * 0.2f, y), Offset(width * 0.8f, y), 2.dp.toPx())
    }
}

private fun DrawScope.gloss() {
    val glow = Brush.linearGradient(
        listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
        Offset.Zero,
        Offset(size.width * 0.45f, size.width * 0.45f),
    )
    drawRect(glow)
    drawRect(Color.White.copy(alpha = 0.45f), style = Stroke(1.dp.toPx()))
}
