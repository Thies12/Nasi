package nl.nasi.app.ui.rack

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.theme.Retro

private val TAPE = Color(0xFF4A3424)

/** De dikke rug van een videoband met een gekleurd etiket. */
internal fun DrawScope.tapeSpine(depth: Float, label: Color, edge: Color) {
    val spine = spinePath(depth)
    drawPath(spine, Retro.Ink)
    drawPath(spine, edge, style = Stroke(1.dp.toPx()))
    drawPath(spineLabel(depth), label)
}

/** Schuin vlak dat met de rug meeloopt. */
private fun DrawScope.spineLabel(depth: Float): Path {
    val left = -depth * 0.82f
    val right = -depth * 0.18f
    val top = size.height * 0.1f
    val bottom = size.height * 0.72f
    return Path().apply {
        moveTo(left, top + left * 0.5f)
        lineTo(right, top + right * 0.5f)
        lineTo(right, bottom + right * 0.5f)
        lineTo(left, bottom + left * 0.5f)
        close()
    }
}

internal fun DrawScope.rim(color: Color) = drawRect(color, style = Stroke(1.5.dp.toPx()))

/** Gekleurde strook met twee spoelen en een venster met tape. */
internal fun DrawScope.reelStrip(color: Color, angle: Float) {
    drawRoundRect(color, cornerRadius = CornerRadius(4.dp.toPx()))
    val radius = size.height * 0.42f
    reel(Offset(size.width * 0.18f, size.height / 2), radius, angle)
    reel(Offset(size.width * 0.82f, size.height / 2), radius, angle)
    window()
}

/** Ronde opening met een spoel met zes tandjes. */
private fun DrawScope.reel(center: Offset, radius: Float, angle: Float) {
    drawCircle(Retro.Ink, radius, center)
    drawCircle(Retro.Cream, radius * 0.6f, center)
    drawCircle(Retro.Ink, radius * 0.38f, center)
    repeat(6) { tooth ->
        rotate(angle + tooth * 60f, center) {
            drawLine(Retro.Cream, center.copy(y = center.y - radius * 0.4f), center.copy(y = center.y - radius * 0.18f), 2.dp.toPx())
        }
    }
}

/** Smal venster in het midden: links een volle en rechts een lege rol tape. */
private fun DrawScope.window() {
    val corner = Offset(size.width * 0.33f, size.height * 0.2f)
    val area = Size(size.width * 0.34f, size.height * 0.6f)
    drawRoundRect(Retro.Cream.copy(alpha = 0.85f), corner, area, CornerRadius(3.dp.toPx()))
    val inset = 2.dp.toPx()
    val height = area.height - inset * 2
    drawRect(TAPE, Offset(corner.x + inset, corner.y + inset), Size(area.width * 0.32f, height))
    drawRect(TAPE, Offset(corner.x + area.width * 0.84f - inset, corner.y + inset), Size(area.width * 0.16f, height))
    drawRoundRect(Retro.Ink, corner, area, CornerRadius(3.dp.toPx()), style = Stroke(1.dp.toPx()))
}
