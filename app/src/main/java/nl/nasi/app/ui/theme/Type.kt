package nl.nasi.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import nl.nasi.app.R

/** Een gewicht uit een variabel letterbestand. */
@OptIn(ExperimentalTextApi::class)
private fun variable(resource: Int, weight: FontWeight) =
    Font(resource, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))

private val WEIGHTS = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

/** Fraunces: een warme schreefletter uit de sfeer van de jaren 70, licht afgerond en zonder krullen. */
@OptIn(ExperimentalTextApi::class)
private fun cut(weight: FontWeight): Font = Font(
    R.font.fraunces,
    weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight.weight),
        FontVariation.Setting("opsz", 36f),
        FontVariation.Setting("SOFT", 40f),
        FontVariation.Setting("WONK", 0f),
    ),
)

private val fraunces = FontFamily(WEIGHTS.map(::cut))
private val dmSans = FontFamily(WEIGHTS.map { variable(R.font.dm_sans, it) })

private val base = Typography()

private fun heading(style: TextStyle, size: Int) = style.copy(
    fontFamily = fraunces,
    fontWeight = FontWeight.SemiBold,
    fontSize = size.sp,
    lineHeight = (size * 1.2f).sp,
    letterSpacing = (-0.2).sp,
)

/** Koppen in Fraunces, de rest in DM Sans. */
internal val nasiTypography = Typography(
    displayLarge = heading(base.displayLarge, 46),
    displayMedium = heading(base.displayMedium, 36),
    displaySmall = heading(base.displaySmall, 30),
    headlineLarge = heading(base.headlineLarge, 28),
    headlineMedium = heading(base.headlineMedium, 25),
    headlineSmall = heading(base.headlineSmall, 22),
    titleLarge = heading(base.titleLarge, 20),
    titleMedium = base.titleMedium.copy(fontFamily = dmSans, fontWeight = FontWeight.SemiBold),
    titleSmall = base.titleSmall.copy(fontFamily = dmSans, fontWeight = FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.copy(fontFamily = dmSans),
    bodyMedium = base.bodyMedium.copy(fontFamily = dmSans),
    bodySmall = base.bodySmall.copy(fontFamily = dmSans),
    labelLarge = base.labelLarge.copy(fontFamily = dmSans, fontWeight = FontWeight.SemiBold),
    labelMedium = base.labelMedium.copy(fontFamily = dmSans),
    labelSmall = base.labelSmall.copy(fontFamily = dmSans),
)
