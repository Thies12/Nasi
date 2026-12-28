package nl.nasi.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Eén rustige kleur voor alle randen en scheidingslijnen; in het donker een zacht blauw. */
@Composable
fun lineColor(): Color =
    if (isNasiDark()) MaterialTheme.colorScheme.outline.copy(alpha = 0.32f) else Retro.Ink.copy(alpha = 0.22f)

/** De dunne rand om kaarten, knoppen en schakelaars. */
@Composable
fun thinBorder(): BorderStroke = BorderStroke(1.dp, lineColor())
