package nl.nasi.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

/** Dun ruitjespapier achter een scherm. */
@Composable
fun Modifier.gridPaper(): Modifier {
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    return drawBehind {
        val step = 40.dp.toPx()
        val width = 1.dp.toPx()
        var x = step
        while (x < size.width) {
            drawLine(line, Offset(x, 0f), Offset(x, size.height), width)
            x += step
        }
        var y = step
        while (y < size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), width)
            y += step
        }
    }
}
