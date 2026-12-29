package nl.nasi.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Wat de gebruiker in Instellingen kiest. */
enum class ThemeMode(val label: String) { SYSTEM("Zoals je telefoon"), LIGHT("Licht"), DARK("Donker") }

internal val lightColors = lightColorScheme(
    primary = Retro.Terracotta,
    onPrimary = Retro.Cream,
    primaryContainer = Retro.Terracotta,
    onPrimaryContainer = Retro.Cream,
    secondary = Retro.Petrol,
    onSecondary = Retro.Cream,
    secondaryContainer = Color(0xFFE8D3A2),
    onSecondaryContainer = Retro.Ink,
    tertiary = Retro.Petrol,
    onTertiary = Retro.Cream,
    background = Retro.Cream,
    onBackground = Retro.Ink,
    surface = Retro.Cream,
    onSurface = Retro.Ink,
    surfaceVariant = Color(0xFFE8DEC6),
    onSurfaceVariant = Color(0xFF574C39),
    surfaceContainerLowest = Color(0xFFFBF7EC),
    surfaceContainerLow = Color(0xFFF1E9D7),
    surfaceContainer = Color(0xFFEDE4CF),
    surfaceContainerHigh = Color(0xFFE8DDC4),
    surfaceContainerHighest = Color(0xFFE1D4B7),
    outline = Color(0xFF7A6C52),
    outlineVariant = Color(0xFFCFC0A0),
    error = Color(0xFFA8241C),
    onError = Retro.Cream,
    // Meldingen onderaan (snackbar): omgekeerd aan de pagina.
    inverseSurface = Retro.Ink,
    inverseOnSurface = Retro.Cream,
    inversePrimary = Retro.Sand,
)

/** Donker is nachtblauw: donkere tinten van Navy, Petrol en Steel, met oranje als accent. */
internal val darkColors = darkColorScheme(
    primary = Retro.Orange,
    onPrimary = Retro.Ink,
    primaryContainer = Retro.Orange,
    onPrimaryContainer = Retro.Ink,
    secondary = Color(0xFF9CBBCB),
    onSecondary = Retro.Ink,
    secondaryContainer = Retro.Petrol,
    onSecondaryContainer = Retro.Cream,
    tertiary = Color(0xFF9CBBCB),
    onTertiary = Retro.Ink,
    background = Color(0xFF0B1E2F),
    onBackground = Retro.Cream,
    surface = Color(0xFF0B1E2F),
    onSurface = Retro.Cream,
    surfaceVariant = Color(0xFF1B4460),
    onSurfaceVariant = Color(0xFFB9CAD4),
    surfaceContainerLowest = Color(0xFF071623),
    surfaceContainerLow = Color(0xFF0F2639),
    surfaceContainer = Color(0xFF122D44),
    surfaceContainerHigh = Retro.Navy,
    surfaceContainerHighest = Color(0xFF1B4460),
    outline = Color(0xFF7F9FB1),
    outlineVariant = Color(0xFF2C516A),
    error = Color(0xFFFF8A7A),
    onError = Retro.Ink,
    inverseSurface = Retro.Cream,
    inverseOnSurface = Retro.Ink,
    inversePrimary = Retro.Terracotta,
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(20.dp),
)

private val LocalDark = staticCompositionLocalOf { false }

@Composable
fun NasiTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val isDark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    CompositionLocalProvider(LocalDark provides isDark) {
        MaterialTheme(
            colorScheme = if (isDark) darkColors else lightColors,
            shapes = shapes,
            typography = nasiTypography(),
            content = content,
        )
    }
}

/** Waar als de app nu donker getoond wordt. */
@Composable
fun isNasiDark(): Boolean = LocalDark.current
