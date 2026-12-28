package nl.nasi.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.rack.silverDisc
import nl.nasi.app.ui.theme.Tint

private val PICTURE = RoundedCornerShape(8.dp)
private val ANGLES = listOf(-8f, 2f, 9f)

/** Wat er bovenuit de map steekt. [lift] is 0 (rust) tot 1 (ingedrukt). */
@Composable
internal fun BoxScope.FolderPictures(files: List<NasEntry>, width: Dp, tint: Tint, lift: Float) {
    val first = files.firstOrNull() ?: return
    if (first.kind == FileKind.AUDIO) {
        Disc(width, tint, lift)
        Picture(first, width * 0.52f, width * 0.52f, width * 0.1f, width * 0.08f - 10.dp * lift, -6f)
        return
    }
    val places = if (files.size == 1) listOf(1) else if (files.size == 2) listOf(0, 2) else listOf(0, 1, 2)
    files.zip(places).forEach { (file, place) ->
        val y = width * (if (place == 1) 0.04f else 0.1f) - (6 + place * 3).dp * lift
        Picture(file, width * 0.42f, width * 0.52f, width * (0.08f + 0.21f * place), y, ANGLES[place])
    }
}

@Composable
private fun Picture(entry: NasEntry, width: Dp, height: Dp, x: Dp, y: Dp, angle: Float) {
    FilePicture(
        entry,
        Modifier.offset(x, y).size(width, height).rotate(angle).clip(PICTURE).border(2.dp, Color.White, PICTURE),
    )
}

/** Een halve cd die naast de hoes uit de map komt. */
@Composable
private fun Disc(width: Dp, tint: Tint, lift: Float) {
    Canvas(Modifier.offset(width * 0.38f, width * 0.08f - 16.dp * lift).size(width * 0.54f)) {
        silverDisc(center, size.minDimension / 2, tint.second, 0.34f)
    }
}
