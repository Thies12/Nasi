package nl.nasi.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

object NasiColors {
    val Background = Color(0xFF0E1214)
    val Panel = Color(0xFF090C0D)
    val Raised = Color(0xFF1A2124)
    val Higher = Color(0xFF253034)
    val Text = Color(0xFFF2F5F4)
    val Secondary = Color(0xFFA5B2B3)
    val Accent = Color(0xFF2CC4B2)
    val OnAccent = Color(0xFF04211E)
    val Error = Color(0xFFFF8A7A)
}

private val colors = darkColorScheme(
    primary = NasiColors.Accent,
    onPrimary = NasiColors.OnAccent,
    primaryContainer = NasiColors.Accent,
    onPrimaryContainer = NasiColors.OnAccent,
    secondary = NasiColors.Accent,
    onSecondary = NasiColors.OnAccent,
    secondaryContainer = NasiColors.Higher,
    onSecondaryContainer = NasiColors.Text,
    tertiary = NasiColors.Accent,
    background = NasiColors.Background,
    onBackground = NasiColors.Text,
    surface = NasiColors.Background,
    onSurface = NasiColors.Text,
    surfaceVariant = NasiColors.Higher,
    onSurfaceVariant = NasiColors.Secondary,
    surfaceContainerLowest = NasiColors.Panel,
    surfaceContainerLow = NasiColors.Raised,
    surfaceContainer = NasiColors.Raised,
    surfaceContainerHigh = NasiColors.Higher,
    surfaceContainerHighest = NasiColors.Higher,
    outline = Color(0xFF5B6A6D),
    outlineVariant = NasiColors.Higher,
    error = NasiColors.Error,
    onError = NasiColors.OnAccent,
)

private val base = Typography()
private val typography = base.copy(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
)

/** Altijd donker. */
@Composable
fun NasiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
}
