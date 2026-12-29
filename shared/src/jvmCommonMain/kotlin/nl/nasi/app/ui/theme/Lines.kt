package nl.nasi.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Eén rustige kleur voor alle randen en scheidingslijnen; in het donker een zacht blauw. */
@Composable
fun lineColor(): Color =
    if (isNasiDark()) MaterialTheme.colorScheme.outline.copy(alpha = 0.32f) else Retro.Ink.copy(alpha = 0.22f)

/**
 * Dun lijntje boven een nummer, voor alle lijsten met nummers behalve boven het eerste. [content] is de
 * tekstkleur van de pagina, zodat het op elke albumkleur zichtbaar is; [start] lijnt uit met de titel.
 */
@Composable
fun SongDivider(content: Color, start: Dp, end: Dp = 16.dp) {
    HorizontalDivider(Modifier.padding(start = start, end = end), thickness = 1.dp, color = content.copy(alpha = 0.2f))
}

/** De dunne rand om kaarten, knoppen en schakelaars. */
@Composable
fun thinBorder(): BorderStroke = BorderStroke(1.dp, lineColor())
