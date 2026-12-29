package nl.nasi.app.ui.rack

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.roundToInt

/** Hoe schuin een doosje staat: de rechterkant zakt. */
const val SKEW = 0.22f

/** Zoveel doosjes worden er vóór en achter het gekozene getekend. */
const val CASES_FRONT = 6
const val CASES_BACK = 8

/** 1 bij het gekozen doosje, 0 vanaf een hele plek ernaast. */
fun pullOf(distance: Float): Float = (1f - abs(distance)).coerceIn(0f, 1f)

/** Waar de doosjes staan, in pixels. De rij loopt van linksonder (voor) naar rechtsboven (achter). */
data class RackGeometry(val areaWidth: Float, val areaHeight: Float, val film: Boolean, val big: Boolean = false) {
    /** Breedte van de voorkant; bij weinig hoogte bepaalt de hoogte de maat. */
    val width: Float = when {
        film && big -> minOf(areaWidth * 0.4f, areaHeight * 0.5f)
        film -> minOf(areaWidth * 0.39f, areaHeight * 0.44f)
        big -> minOf(areaWidth * 0.44f, areaHeight * 0.62f)
        else -> minOf(areaWidth * 0.45f, areaHeight * 0.62f)
    }
    val height: Float = if (film) width * 1.7f else width
    val spine: Float = width * if (film) 0.18f else 0.09f
    private val stepX: Float = areaWidth * 0.054f
    val stepY: Float = areaHeight * 0.046f
    private val top: Float = (areaHeight - height - SKEW * width) * 0.55f
    // Een grote bak begint verder naar links, zodat het gekozene vrij kan uitschuiven zonder eraf te vallen.
    private val left: Float = areaWidth * if (big) 0.06f else 0.13f
    private val out: Float = width * if (film) { if (big) 0.9f else 0.8f } else { if (big) 0.8f else 0.65f }

    /** Linkerbovenhoek van een doosje; [distance] is hoeveel plekken het achter het gekozene staat. */
    fun place(distance: Float): Offset {
        val pull = FastOutSlowInEasing.transform(pullOf(distance))
        return Offset(left + distance * stepX + pull * out, top - distance * stepY)
    }

    /** Welk doosje ligt onder [point]? Zelf uitrekenen: het schuintrekken verschuift de raakvlakken niet. */
    fun hit(point: Offset, position: Float, range: IntRange): Int? {
        val center = position.roundToInt()
        val first = (center - CASES_FRONT).coerceAtLeast(range.first)
        val last = (center + CASES_BACK).coerceAtMost(range.last)
        // Van voor naar achter: het voorste doosje wint.
        return (first..last).firstOrNull { index ->
            val at = place(index - position)
            val x = point.x - at.x
            val y = point.y - at.y - SKEW * x
            x in -spine..width && y in 0f..height
        }
    }
}
