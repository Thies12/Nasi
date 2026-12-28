package nl.nasi.app.cast

import nl.nasi.app.ui.music.CD_SPINE
import nl.nasi.app.ui.rack.SKEW

/** Zoveel van de voorkant steekt de schijf rechts uit, en zo groot is zijn straal. */
internal const val DISC_OUT = 0.22f
internal const val DISC_RADIUS = 0.46f

/** Deel van het plaatje dat het doosje met schijf mag vullen. */
private const val FILL = 0.84f

/** Waar het doosje in een vierkant plaatje staat; [left] en [top] zijn de linkerbovenhoek van de voorkant. */
data class TvArtGeometry(val left: Float, val top: Float, val width: Float) {
    val spine: Float get() = width * CD_SPINE
    val discRadius: Float get() = width * DISC_RADIUS
    val discCenterX: Float get() = width - discRadius + width * DISC_OUT
}

/** Het geheel (rug, voorkant, uitgeschoven schijf en schuinte) in het midden van het plaatje. */
fun tvArtGeometry(size: Int): TvArtGeometry {
    // In voorkantbreedtes: links de rug, rechts de schijf; boven de punt van de rug, onder de schuine hoek.
    val wide = CD_SPINE + 1f + DISC_OUT
    val above = CD_SPINE * (0.5f + SKEW)
    val tall = above + 1f + SKEW * (1f + DISC_OUT / 2)
    val width = size * FILL / maxOf(wide, tall)
    val left = (size - wide * width) / 2 + CD_SPINE * width
    val top = (size - tall * width) / 2 + above * width
    return TvArtGeometry(left, top, width)
}
