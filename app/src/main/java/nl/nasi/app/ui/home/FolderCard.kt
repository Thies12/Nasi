package nl.nasi.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.isNasiDark
import nl.nasi.app.ui.theme.tintFor

/** Gekleurde map met plaatjes die erbovenuit steken. Lang indrukken opent de gewone maplijst. */
@Composable
fun FolderCard(
    item: FolderItem,
    modifier: Modifier = Modifier,
    longClickLabel: String = "Als lijst",
    /** Null opent bij lang indrukken de gewone maplijst. */
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val tint = tintFor(item.path)
    val touches = remember { MutableInteractionSource() }
    val lift = pressLift(touches, "map openen")
    val label = countLabel(item)
    BoxWithConstraints(modifier.aspectRatio(1f).cardClick(item, touches, longClickLabel, onLongClick, onClick)) {
        val width = maxWidth
        Back(tint, Modifier.matchParentSize())
        FolderPictures(item.preview, width, tint, lift)
        Front(tint, lift, Modifier.matchParentSize())
        // Het aantal groeit met grote letters maar beperkt mee, anders is er geen plek voor de naam.
        val density = LocalDensity.current
        val shrink = minOf(density.fontScale, 1.3f) / density.fontScale
        val small = MaterialTheme.typography.labelSmall
        val count = small.copy(fontSize = small.fontSize * shrink, lineHeight = small.lineHeight * shrink)
        val below = with(density) { count.lineHeight.toDp() }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 12.dp, end = 10.dp, bottom = 10.dp)) {
            // De hoge kant van het voorvlak begint op 54% van boven.
            FitTitle(item.title, tint.on, width - 22.dp, width * 0.46f - 12.dp - below)
            Text(label, color = tint.on, style = count, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** In het donker een lichte blauwe rand, zodat blauwe mappen niet wegvallen tegen de achtergrond. */
@Composable
private fun folderEdge(): Color = if (isNasiDark()) MaterialTheme.colorScheme.outline.copy(alpha = 0.45f) else Retro.Ink.copy(alpha = 0.4f)

@Composable
internal fun Back(tint: Tint, modifier: Modifier) {
    val color = lerp(tint.base, Color.Black, 0.25f)
    val edge = folderEdge()
    Canvas(modifier) {
        val path = folderBack(size, 14.dp.toPx())
        drawPath(path, color)
        drawPath(path, edge, style = Stroke(1.dp.toPx()))
    }
}

/** De voorkant kantelt een beetje open bij het indrukken. */
@Composable
internal fun Front(tint: Tint, lift: Float, modifier: Modifier) {
    val edge = folderEdge()
    Canvas(
        modifier.graphicsLayer {
            transformOrigin = TransformOrigin(0.5f, 1f)
            rotationX = -12f * lift
        },
    ) {
        val path = folderFront(size, 14.dp.toPx())
        drawPath(path, tint.base)
        drawPath(path, edge, style = Stroke(1.dp.toPx()))
    }
}

/** Alleen de gekleurde map, zonder inhoud. */
@Composable
fun EmptyFolder(tint: Tint, modifier: Modifier = Modifier) {
    Box(modifier) {
        Back(tint, Modifier.matchParentSize())
        Front(tint, 0f, Modifier.matchParentSize())
    }
}
