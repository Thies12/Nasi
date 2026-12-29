package nl.nasi.desktop.music

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.music.CdStage
import nl.nasi.app.ui.music.MiniPlayer
import nl.nasi.app.ui.music.MusicSource
import nl.nasi.app.ui.music.PlayerPage
import nl.nasi.app.ui.music.VolumeControl
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.tintFor

private val CARD_MAX = 720.dp

@Composable
private fun source(music: DesktopMusic): MusicSource {
    val state by music.state.collectAsStateWithLifecycle()
    val volume by music.volume.collectAsStateWithLifecycle()
    return MusicSource(state, music, VolumeControl(volume, music::setVolume))
}

/** De minispeler onderaan, als los kaartje. */
@Composable
fun MiniCard(music: DesktopMusic, tint: Tint, onExpand: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp), Alignment.Center) {
        Box(Modifier.widthIn(max = CARD_MAX)) { MiniPlayer(source(music), tint, onExpand, music::stop) }
    }
}

/** De grote speler met het cd-doosje. */
@Composable
fun NowPlaying(music: DesktopMusic, onClose: () -> Unit) {
    val source = source(music)
    val song = source.cover ?: return
    val tint = tintFor(song.path.parent ?: song.path)
    PlayerPage(
        source,
        tint,
        header = {
            Row(Modifier.fillMaxWidth().padding(4.dp)) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Speler sluiten", tint = tint.on) }
            }
        },
        onClose = onClose,
    ) { modifier, down -> CdStage(source, tint, down, modifier) }
}
