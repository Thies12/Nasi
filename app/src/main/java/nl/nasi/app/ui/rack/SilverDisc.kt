package nl.nasi.app.ui.rack

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.theme.Retro

/** Zachte kleuren rondom: daaraan zie je dat de schijf draait. */
private val SHINE = arrayOf(
    0f to Color(0xFFE6E6E2),
    0.08f to Color(0xFFCFD6DC),
    0.14f to Color(0xFFE9D3C0),
    0.20f to Color(0xFFD8DCDC),
    0.34f to Color(0xFFEFEFEC),
    0.48f to Color(0xFFC9CED0),
    0.58f to Color(0xFFCBDBE2),
    0.64f to Color(0xFFDFCBD6),
    0.72f to Color(0xFFDCDEDA),
    0.84f to Color(0xFFF1F1EE),
    1f to Color(0xFFE6E6E2),
)

// Eén kwast voor alle schijven; het midden ligt op nul, dus de schijf wordt verschoven getekend.
private val BRUSH = Brush.sweepGradient(*SHINE, center = Offset.Zero)

/** Een zilveren cd met in het midden een rondje in [label], [labelSize] keer zo groot als de schijf. */
internal fun DrawScope.silverDisc(center: Offset, radius: Float, label: Color, labelSize: Float = 0.09f) {
    translate(center.x, center.y) { drawCircle(BRUSH, radius, Offset.Zero) }
    drawCircle(Retro.Ink.copy(alpha = 0.25f), radius, center, style = Stroke(1.dp.toPx()))
    drawCircle(Color(0xFFCFD0CC), radius * maxOf(0.24f, labelSize), center)
    drawCircle(label, radius * labelSize, center)
    drawCircle(Color(0xFFF0F0EC), radius * minOf(0.07f, labelSize * 0.7f), center)
}
