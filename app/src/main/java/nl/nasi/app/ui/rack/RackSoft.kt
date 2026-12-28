package nl.nasi.app.ui.rack

import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Hoe ver weg een doosje voelt: 0 bij het gekozene en de buren, 1 helemaal achterin of vooraan. */
internal fun depthOf(distance: Float): Float = ((abs(distance) - 1f) / 7f).coerceIn(0f, 1f)

/** Wazige doosjes staan in drie groepen: elk wordt zo zelden opnieuw getekend en verder alleen verschoven. */
internal fun calmDistance(distance: Float): Float {
    val far = abs(distance)
    val calm = when {
        far < 1.5f -> return distance
        far < 3.5f -> 2.5f
        far < 6.5f -> 5f
        else -> 8f
    }
    return if (distance < 0) -calm else calm
}

/** Een groep doosjes die samen één waas krijgt; [from] en [to] tellen vanaf het gekozene. */
internal class BlurGroup(val from: Int, val to: Int, val radius: Dp)

/** Van achter naar voor. Eén waas per groep is veel lichter dan een waas per doosje. */
internal val blurGroups = listOf(
    BlurGroup(CASES_BACK, 4, 5.dp),
    BlurGroup(3, 2, 1.5.dp),
    BlurGroup(1, -1, 0.dp),
    BlurGroup(-2, -3, 1.5.dp),
    BlurGroup(-4, -CASES_FRONT, 5.dp),
)

/** Vóór Android 12 kan een waas niet; daar doen alleen de nevel en de randen het werk. */
internal fun Modifier.groupBlur(radius: Dp): Modifier =
    if (radius == 0.dp || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) this else graphicsLayer {
        renderEffect = BlurEffect(radius.toPx(), radius.toPx(), TileMode.Decal)
    }

/** De bak loopt aan alle kanten zacht weg in de achtergrond. */
internal fun Modifier.softEdges(): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val side = 0.14f
        drawRect(
            Brush.horizontalGradient(0f to Color.Transparent, side to Color.Black, 1f - side / 2 to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, side to Color.Black, 1f - side to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }

/**
 * Zachte schaduw uit doorzichtige lagen; een echte waas per beeldje is te zwaar bij het bladeren.
 * [near] geeft veel dunne lagen zonder zichtbare randjes, verder weg verbergt de waas die toch.
 */
internal fun DrawScope.softShadow(pull: Float, near: Boolean) {
    val layers = if (near) 24 else 5
    val reach = (10 + 14 * pull).dp.toPx()
    val color = Color.Black.copy(alpha = (0.26f + 0.08f * pull) / layers)
    for (layer in 1..layers) {
        val grow = reach * layer / layers
        drawRoundRect(
            color,
            Offset(-grow, reach * 0.4f - grow),
            Size(size.width + grow * 2, size.height + grow * 2),
            CornerRadius(grow),
        )
    }
}

/** Nevel in de kleur van de achtergrond over de voorkant en de rug. */
internal fun DrawScope.haze(color: Color, distance: Float, spine: Float) {
    val strength = depthOf(distance) * 0.6f
    if (strength <= 0f) return
    drawRect(color, alpha = strength)
    drawPath(spinePath(spine), color, alpha = strength)
}
