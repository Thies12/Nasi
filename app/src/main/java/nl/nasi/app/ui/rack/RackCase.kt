package nl.nasi.app.ui.rack

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.isNasiDark
import nl.nasi.app.ui.theme.tintFor

/** Een cd-doosje of videoband op zijn plek in de bak. [distance] is de afstand tot het gekozene. */
@Composable
fun RackCase(item: RackItem, geometry: RackGeometry, distance: () -> Float) {
    val tint = tintFor(item.colorPath)
    val density = LocalDensity.current
    val where by rememberUpdatedState(distance)
    val calm = remember { derivedStateOf { calmDistance(where()) } }
    val drawn = { calm.value }
    val sized = with(density) { Modifier.size(geometry.width.toDp(), geometry.height.toDp()) }
    Box(
        Modifier
            .offset {
                val at = geometry.place(distance())
                IntOffset(at.x.toInt(), at.y.toInt())
            }
            .then(sized),
    ) {
        if (geometry.film) Tape(item, tint, geometry, drawn) else CdCase(item, tint, geometry, drawn)
    }
}

/** Hoes die schuin staat, met links de rug; bij het gekozen doosje komt de schijf er rechts uit. */
@Composable
private fun CdCase(item: RackItem, tint: Tint, geometry: RackGeometry, distance: () -> Float) {
    val mist = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .fillMaxSize()
            .drawWithContent {
                skewed {
                    softShadow(pullOf(distance()), abs(distance()) < 1.5f)
                    peekingDisc(pullOf(distance()), tint.base)
                    spine(geometry.spine, tint.base)
                    drawContent()
                    hinge(geometry.spine)
                    gloss()
                    haze(mist, distance(), geometry.spine)
                }
            }
            .background(tint.base),
    ) {
        item.cover?.let { Thumbnail(it, Modifier.fillMaxSize()) }
    }
}

/** Staande videoband: dikke rug met etiket, de poster groot en onderin de spoelen. */
@Composable
private fun Tape(item: RackItem, tint: Tint, geometry: RackGeometry, distance: () -> Float) {
    val mist = MaterialTheme.colorScheme.background
    // In het donker een lichte rand, anders valt de band weg.
    val edge = if (isNasiDark()) Retro.Cream.copy(alpha = 0.28f) else Retro.Ink
    val (gap, strip) = with(LocalDensity.current) { (geometry.width * 0.04f).toDp() to (geometry.width * 0.24f).toDp() }
    Column(
        Modifier
            .fillMaxSize()
            .drawWithContent {
                skewed {
                    softShadow(pullOf(distance()), abs(distance()) < 1.5f)
                    tapeSpine(geometry.spine, tint.base, edge)
                    drawContent()
                    rim(edge)
                    haze(mist, distance(), geometry.spine)
                }
            }
            .background(Retro.Ink)
            .padding(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        Box(Modifier.fillMaxWidth().weight(1f).background(Color.White).padding(2.dp)) {
            item.cover?.let { Thumbnail(it, Modifier.fillMaxSize()) }
        }
        // De spoelen draaien mee met het bladeren.
        Canvas(Modifier.fillMaxWidth().height(strip)) { reelStrip(tint.base, -distance() * 150f) }
    }
}
