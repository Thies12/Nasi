package nl.nasi.app.ui.rack

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.theme.Retro

/** Tekent [block] schuin: de rechterkant zakt. */
internal fun ContentDrawScope.skewed(block: () -> Unit) {
    drawIntoCanvas { canvas ->
        canvas.save()
        canvas.skew(0f, SKEW)
        block()
        canvas.restore()
    }
}

/** De rug links van de voorkant, als een schuin vlak van [depth] breed. */
internal fun DrawScope.spinePath(depth: Float): Path = Path().apply {
    moveTo(0f, 0f)
    lineTo(-depth, -depth * 0.5f)
    lineTo(-depth, size.height - depth * 0.5f)
    lineTo(0f, size.height)
    close()
}

internal fun DrawScope.spine(depth: Float, color: Color) {
    val path = spinePath(depth)
    drawPath(path, color)
    drawPath(path, Color.White.copy(alpha = 0.6f), style = Stroke(1.dp.toPx()))
}

/** Het zilveren schijfje dat rechts uit het doosje schuift; [pull] loopt van 0 tot 1. */
internal fun DrawScope.peekingDisc(pull: Float, label: Color) {
    if (pull <= 0f) return
    val radius = size.width * 0.46f
    val center = Offset(size.width - radius + size.width * 0.22f * pull, size.height / 2)
    rotate(90f * pull, center) { silverDisc(center, radius, label) }
}

/** De donkere scharnierstrook met ribbels. */
internal fun DrawScope.hinge(width: Float) {
    drawRect(Retro.Ink, size = Size(width, size.height))
    for (place in listOf(0.12f, 0.17f, 0.22f, 0.78f, 0.83f, 0.88f)) {
        val y = size.height * place
        drawLine(Retro.Cream.copy(alpha = 0.45f), Offset(width * 0.2f, y), Offset(width * 0.8f, y), 1.5.dp.toPx())
    }
}

/** Lichte glans over het plastic met een dunne lichte rand. */
internal fun DrawScope.gloss() {
    drawRect(Brush.linearGradient(0f to Color.White.copy(alpha = 0.28f), 0.45f to Color.Transparent))
    drawRoundRect(
        Color.White.copy(alpha = 0.45f),
        cornerRadius = CornerRadius(3.dp.toPx()),
        style = Stroke(1.dp.toPx()),
    )
}
