package nl.nasi.app.ui.music

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.theme.Retro

/** Breedte gedeeld door hoogte van de tv. */
const val TV_RATIO = 1.25f

/** Een beeld uit de film in een ouderwetse televisie. */
@Composable
fun TvFrame(picture: NasEntry?, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val width = maxWidth
        val height = maxHeight
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val line = 3.dp.toPx()
            drawLine(Retro.Ink, Offset(w * 0.5f, h * 0.18f), Offset(w * 0.3f, h * 0.02f), line, StrokeCap.Round)
            drawLine(Retro.Ink, Offset(w * 0.5f, h * 0.18f), Offset(w * 0.7f, h * 0.02f), line, StrokeCap.Round)
            val corner = CornerRadius(w * 0.08f)
            drawRoundRect(Retro.Brown, Offset(0f, h * 0.16f), Size(w, h * 0.76f), corner)
            drawRoundRect(Retro.Ink, Offset(0f, h * 0.16f), Size(w, h * 0.76f), corner, style = Stroke(line))
            drawRoundRect(Retro.Ink, Offset(w * 0.05f, h * 0.22f), Size(w * 0.72f, h * 0.64f), CornerRadius(w * 0.06f))
            drawCircle(Retro.Cream, w * 0.045f, Offset(w * 0.88f, h * 0.34f))
            drawCircle(Retro.Cream, w * 0.045f, Offset(w * 0.88f, h * 0.48f))
            for (slot in 0..3) {
                val y = h * (0.62f + 0.05f * slot)
                drawLine(Retro.Ink, Offset(w * 0.82f, y), Offset(w * 0.94f, y), line, StrokeCap.Round)
            }
            drawLine(Retro.Ink, Offset(w * 0.2f, h * 0.92f), Offset(w * 0.14f, h), line * 2, StrokeCap.Round)
            drawLine(Retro.Ink, Offset(w * 0.8f, h * 0.92f), Offset(w * 0.86f, h), line * 2, StrokeCap.Round)
        }
        Box(
            Modifier
                .offset(width * 0.08f, height * 0.26f)
                .size(width * 0.66f, height * 0.56f)
                .clip(RoundedCornerShape(16.dp)),
        ) {
            if (picture != null) Thumbnail(picture, Modifier.fillMaxSize())
        }
    }
}
