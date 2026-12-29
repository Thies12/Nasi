package nl.nasi.app.ui.cast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.cast.CastState
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.music.CastSource
import nl.nasi.app.ui.music.SeekBar
import nl.nasi.app.ui.music.TransportButtons
import nl.nasi.app.ui.music.TvRow
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.tintFor

/** Dezelfde kleur als de speler: die van de map van wat er speelt. */
fun castTint(state: CastState): Tint {
    val path = state.current?.path ?: return tintFor(NasPath("tv"))
    return tintFor(path.parent ?: path)
}

/** Titel, tijd, knoppen en volume van wat er op de tv of speaker speelt. */
@Composable
fun CastControls(state: CastState, tint: Tint, modifier: Modifier = Modifier) {
    val source = CastSource(state, LocalContainer.current.cast)
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.kind == null) {
            Text(if (state.audioOnly) "Kies een nummer." else "Kies een nummer, film of foto.", color = tint.on, textAlign = TextAlign.Center)
        } else {
            Text(
                state.title,
                color = tint.on,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (state.artist.isNotEmpty()) Text(state.artist, color = tint.on)
        }
        state.message?.let { Text(it, color = tint.on, textAlign = TextAlign.Center) }
        if (source.playable) {
            SeekBar(source, tint)
            TransportButtons(source, tint)
        }
        source.tv?.let { TvRow(it, tint) }
    }
}
