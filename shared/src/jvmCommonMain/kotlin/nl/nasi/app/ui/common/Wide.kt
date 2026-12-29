package nl.nasi.app.ui.common

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/** Vanaf deze maat van het inhoudsdeel is er ruimte voor de brede indeling (tablet). */
val WIDE_WIDTH = 600.dp

/** Een liggende telefoon is wel breed maar niet hoog genoeg. */
val WIDE_HEIGHT = 480.dp

fun isWide(width: Dp, height: Dp): Boolean = width >= WIDE_WIDTH && height >= WIDE_HEIGHT

private const val SMALLEST_TILE = 180f
private const val LARGEST_TILE = 320f

/** Aantal kolommen voor foto's op een breed scherm: bij weinig foto's worden de tegels groter. */
fun tileColumns(width: Float, count: Int, gap: Float = 8f): Int {
    val most = ((width + gap) / (SMALLEST_TILE + gap)).toInt().coerceAtLeast(1)
    val least = ceil((width + gap) / (LARGEST_TILE + gap)).toInt().coerceIn(1, most)
    return count.coerceIn(least, most)
}
