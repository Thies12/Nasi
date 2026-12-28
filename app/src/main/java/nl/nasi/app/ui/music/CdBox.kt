package nl.nasi.app.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.rack.gloss
import nl.nasi.app.ui.rack.hinge
import nl.nasi.app.ui.rack.skewed
import nl.nasi.app.ui.rack.softShadow
import nl.nasi.app.ui.rack.spine
import nl.nasi.app.ui.theme.Tint

/** Breedte van de rug en de scharnierstrook, als deel van de voorkant. */
const val CD_SPINE = 0.09f

/** Een schuin cd-doosje met hoes, getekend met dezelfde onderdelen als de bak. */
@Composable
fun CdBox(cover: NasEntry?, tint: Tint, side: Dp, shadow: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(side)
            // Een eigen laag: bij vegen en draaien hoeft het doosje niet opnieuw getekend te worden.
            .graphicsLayer()
            .drawWithContent {
                val depth = size.width * CD_SPINE
                skewed {
                    if (shadow) softShadow(0f, near = true)
                    spine(depth, tint.second)
                    drawContent()
                    hinge(depth)
                    gloss()
                }
            }
            .background(tint.base),
    ) {
        if (cover != null) Thumbnail(cover, Modifier.fillMaxSize())
    }
}
