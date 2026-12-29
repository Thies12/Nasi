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
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.rack.silverDisc
import nl.nasi.app.ui.theme.Tint

private val PICTURE = RoundedCornerShape(8.dp)

/** De hoes en een halve cd die bovenuit de map steken. [lift] is 0 (rust) tot 1 (ingedrukt). */
@Composable
internal fun BoxScope.FolderPictures(files: List<NasEntry>, width: Dp, tint: Tint, lift: Float) {
    val cover = files.firstOrNull() ?: return
    Disc(width, tint, lift)
    Picture(cover, width * 0.52f, width * 0.52f, width * 0.1f, width * 0.08f - 10.dp * lift, -6f)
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
