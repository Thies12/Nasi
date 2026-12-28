package nl.nasi.tv.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import nl.nasi.tv.R

val Ink = Color(0xFF271F12)
val Cream = Color(0xFFF5EFE1)
val Orange = Color(0xFFDF7216)

@OptIn(ExperimentalTextApi::class)
private fun cut(resource: Int, weight: FontWeight, vararg extra: FontVariation.Setting) = Font(
    resource,
    weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight), *extra),
)

@OptIn(ExperimentalTextApi::class)
val Fraunces = FontFamily(
    cut(
        R.font.fraunces, FontWeight.Bold,
        FontVariation.Setting("opsz", 36f), FontVariation.Setting("SOFT", 40f), FontVariation.Setting("WONK", 0f),
    ),
)

val DmSans = FontFamily(cut(R.font.dm_sans, FontWeight.Normal), cut(R.font.dm_sans, FontWeight.Bold))

/** Een honderdste van de schermhoogte: zo schaalt alles zoals in het ontwerp. */
val LocalVh = staticCompositionLocalOf { Dp(5.4f) }

@Composable
fun vh(count: Float): Dp = LocalVh.current * count

/** Lettergrootte in vh, los van de lettergrootte van het systeem. */
@Composable
fun vhText(count: Float): TextUnit = with(LocalDensity.current) { vh(count).toSp() }

@Composable
fun body(size: Float, color: Color, bold: Boolean = false) = TextStyle(
    color = color,
    fontFamily = DmSans,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontSize = vhText(size),
    lineHeight = vhText(size * 1.25f),
)

@Composable
fun title(size: Float, color: Color) = TextStyle(
    color = color,
    fontFamily = Fraunces,
    fontWeight = FontWeight.Bold,
    fontSize = vhText(size),
    lineHeight = vhText(size * 1.18f),
)

/** #RRGGBB van de telefoon; iets anders geeft [fallback]. */
fun hex(text: String, fallback: Color): Color {
    if (text.length != 7 || text[0] != '#') return fallback
    val value = text.substring(1).toLongOrNull(16) ?: return fallback
    return Color(0xFF000000L or value)
}

fun clock(ms: Long): String {
    val all = (ms / 1000).coerceAtLeast(0)
    val rest = "%02d".format(all % 60)
    val minutes = all / 60 % 60
    return if (all >= 3600) "${all / 3600}:${"%02d".format(minutes)}:$rest" else "$minutes:$rest"
}
