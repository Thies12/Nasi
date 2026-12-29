package nl.nasi.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import nl.nasi.app.res.Res
import nl.nasi.app.res.dm_sans
import nl.nasi.app.res.fraunces
import org.jetbrains.compose.resources.FontResource

/** Een gewicht uit een variabel letterbestand. */
@OptIn(ExperimentalTextApi::class)
@Composable
private fun variable(resource: FontResource, weight: FontWeight) =
    Font(resource, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val WEIGHTS = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

/** Fraunces: een warme schreefletter uit de sfeer van de jaren 70, licht afgerond en zonder krullen. */
@OptIn(ExperimentalTextApi::class)
@Composable
private fun cut(weight: FontWeight): Font = Font(
    Res.font.fraunces,
    weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("opsz", 36f),
        FontVariation.Setting("SOFT", 40f),
        FontVariation.Setting("WONK", 0f),
    ),
)

private val base = Typography()

private fun heading(fraunces: FontFamily, style: TextStyle, size: Int) = style.copy(
    fontFamily = fraunces,
    fontWeight = FontWeight.SemiBold,
    fontSize = size.sp,
    lineHeight = (size * 1.2f).sp,
    letterSpacing = (-0.2).sp,
)

/** Koppen in Fraunces, de rest in DM Sans. */
@Composable
internal fun nasiTypography(): Typography {
    val cuts = WEIGHTS.map { cut(it) }
    val plain = WEIGHTS.map { variable(Res.font.dm_sans, it) }
    return remember(cuts, plain) { typography(FontFamily(cuts), FontFamily(plain)) }
}

private fun typography(fraunces: FontFamily, dmSans: FontFamily) = Typography(
    displayLarge = heading(fraunces, base.displayLarge, 46),
    displayMedium = heading(fraunces, base.displayMedium, 36),
    displaySmall = heading(fraunces, base.displaySmall, 30),
    headlineLarge = heading(fraunces, base.headlineLarge, 28),
    headlineMedium = heading(fraunces, base.headlineMedium, 25),
    headlineSmall = heading(fraunces, base.headlineSmall, 22),
    titleLarge = heading(fraunces, base.titleLarge, 20),
    titleMedium = base.titleMedium.copy(fontFamily = dmSans, fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontFamily = dmSans, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontFamily = dmSans),
    bodyMedium = base.bodyMedium.copy(fontFamily = dmSans),
    bodySmall = base.bodySmall.copy(fontFamily = dmSans),
    labelLarge = base.labelLarge.copy(fontFamily = dmSans, fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontFamily = dmSans),
    labelSmall = base.labelSmall.copy(fontFamily = dmSans),
)
