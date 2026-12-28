package nl.nasi.app.ui.music

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.cast.CastButton
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.tintFor

/** De grote speler, voor muziek op de telefoon en op de tv. */
@Composable
fun NowPlayingScreen(onRest: (Boolean) -> Unit) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val state by container.music.state.collectAsStateWithLifecycle()
    val casting by container.cast.state.collectAsStateWithLifecycle()
    val onTv = (casting.connected || casting.connecting != null) && casting.kind == FileKind.AUDIO
    val source = if (onTv) CastSource(casting, container.cast)
    else MusicSource(state, container.music)
    val song = source.cover
    if (song == null) {
        Scaffold(topBar = { NasiTopBar("Nu aan het spelen", back = true, menu = false, cast = true) }) { padding ->
            Message(Icons.Rounded.MusicOff, "Geen muziek", "Kies een nummer om te beginnen.", Modifier.padding(padding))
        }
        return
    }
    val tint = tintFor(song.path.parent ?: song.path)
    PlayerPage(
        source,
        tint,
        header = { PlayerTopBar(tint, actions::back) },
        onClose = actions::back,
        onRest = onRest,
    ) { modifier, down -> CdStage(source, tint, down, modifier) }
}

/** Pijltje omlaag links, casten rechts. */
@Composable
private fun PlayerTopBar(tint: Tint, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Speler sluiten", tint = tint.on) }
        Spacer(Modifier.weight(1f))
        CastButton(tint = tint.on)
    }
}
