package nl.nasi.app.ui.start

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.Thumbnail

/** Het grote plaatje bovenaan Start. */
@Composable
fun HeroBanner(hero: Hero, onPlay: () -> Unit) {
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Niet hoger dan een flink deel van het scherm, ook liggend.
        // Op een telefoon klein genoeg dat de eerste rij zonder schuiven te zien is.
        val wide = maxWidth >= 600.dp
        val height = if (wide) min(maxWidth * 0.4f, screenHeight * 0.45f) else min(maxWidth * 0.55f, screenHeight * 0.3f)
            .coerceAtLeast(190.dp)
        Box(Modifier.fillMaxWidth().height(height).clickable(onClickLabel = "Openen", onClick = onPlay)) {
            Thumbnail(hero.entry, Modifier.fillMaxSize())
            // Het donkere vlak hoort bij de tekst: zo blijft het plaatje erboven helder.
            val fade = Brush.verticalGradient(
                0f to Color.Transparent,
                0.3f to MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                0.6f to MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                0.98f to MaterialTheme.colorScheme.background,
                1f to MaterialTheme.colorScheme.background,
            )
            Column(
                Modifier.align(Alignment.BottomStart).fillMaxWidth().background(fade)
                    .padding(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 16.dp),
            ) {
                Text(hero.label, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.labelLarge)
                Text(
                    hero.title,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hero.progress != null) {
                    LinearProgressIndicator(
                        progress = { hero.progress },
                        modifier = Modifier.padding(vertical = 6.dp).fillMaxWidth(0.5f),
                        drawStopIndicator = {},
                    )
                }
                Button(onClick = onPlay, Modifier.padding(top = 6.dp)) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.padding(end = 6.dp))
                    Text(if (hero.entry.kind == FileKind.VIDEO) "Afspelen" else "Bekijken")
                }
            }
        }
    }
}
