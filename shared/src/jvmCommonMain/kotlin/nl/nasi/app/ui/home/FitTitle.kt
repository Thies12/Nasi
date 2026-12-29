package nl.nasi.app.ui.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val SMALLEST = 9.dp
private const val LINES = 2

private class Fitted(val style: TextStyle, val lines: Int)

/** Titel die binnen [width] bij [height] blijft: eerst kleinere letters, pas daarna puntjes. */
@Composable
internal fun FitTitle(text: String, color: Color, width: Dp, height: Dp) {
    val style = MaterialTheme.typography.titleSmall
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val fitted = remember(text, style, width, height, density) { fit(measurer, density, text, style, width, height) }
    Text(text, color = color, style = fitted.style, maxLines = fitted.lines, overflow = TextOverflow.Ellipsis)
}

private fun fit(measurer: TextMeasurer, density: Density, text: String, style: TextStyle, width: Dp, height: Dp): Fitted =
    with(density) {
        val room = Constraints(maxWidth = width.roundToPx().coerceAtLeast(1))
        val tallest = height.roundToPx()
        val spacing = style.lineHeight.value / style.fontSize.value
        fun sized(pixels: Float) = style.copy(fontSize = pixels.toSp(), lineHeight = (pixels * spacing).toSp())
        fun measure(pixels: Float) = measurer.measure(text, sized(pixels), constraints = room, maxLines = LINES)
        val smallest = SMALLEST.toPx()
        var size = style.fontSize.toPx()
        while (size >= smallest) {
            val result = measure(size)
            if (!result.hasVisualOverflow && result.size.height <= tallest && wholeWords(result, text)) {
                return Fitted(sized(size), LINES)
            }
            size -= 1f
        }
        val last = measure(smallest)
        val two = last.size.height <= tallest && wholeWords(last, text)
        Fitted(sized(smallest), if (two) LINES else 1)
    }

/** Geen regel die midden in een woord stopt. */
private fun wholeWords(result: TextLayoutResult, text: String): Boolean = (0 until result.lineCount - 1).all { line ->
    val end = result.getLineEnd(line)
    end !in 1 until text.length || text[end - 1].isWhitespace() || text[end - 1] == '-' || text[end].isWhitespace()
}
