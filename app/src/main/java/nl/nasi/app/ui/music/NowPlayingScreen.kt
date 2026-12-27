package nl.nasi.app.ui.music

import nl.nasi.app.ui.cast.CastControls
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.cast.CastState
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.playback.MusicController
import nl.nasi.app.playback.MusicState
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.common.Thumbnail

/** De grote speler met de wachtrij; naast elkaar als het scherm breed is. */
@Composable
fun NowPlayingScreen() {
    val music = LocalContainer.current.music
    val state by music.state.collectAsStateWithLifecycle()
    val casting by LocalContainer.current.cast.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { NasiTopBar("Nu aan het spelen", back = true, menu = false, cast = true) }) { padding ->
        if (casting.connected && casting.kind == FileKind.AUDIO) {
            CastMusic(casting, Modifier.padding(padding))
            return@Scaffold
        }
        val song = state.current
        if (song == null) {
            Message(Icons.Rounded.MusicOff, "Geen muziek", "Kies een nummer om te beginnen.", Modifier.padding(padding))
            return@Scaffold
        }
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val big = maxWidth >= 600.dp && maxHeight >= 600.dp
            val side = maxWidth > maxHeight
            when {
                // Genoeg hoogte: de hoes vult wat de knoppen overlaten, de wachtrij staat ernaast.
                side && maxHeight >= 480.dp -> Row(Modifier.fillMaxSize()) {
                    Player(song, state, music, big, Modifier.weight(1f).fillMaxHeight(), fillHeight = true)
                    LazyColumn(Modifier.weight(1f).fillMaxHeight()) { queue(state, music) }
                }
                side -> Row(Modifier.fillMaxSize()) {
                    LazyColumn(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        item { Player(song, state, music, big, coverWidth = 180.dp) }
                    }
                    LazyColumn(Modifier.weight(1f)) { queue(state, music) }
                }
                else -> {
                    val cover = if (big) minOf(maxWidth - 96.dp, maxHeight * 0.52f) else 340.dp
                    LazyColumn(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        item { Player(song, state, music, big, coverWidth = cover) }
                        queue(state, music)
                    }
                }
            }
        }
    }
}

/** De muziek speelt op de tv: hoes, bediening en wachtrij. */
@Composable
private fun CastMusic(state: CastState, modifier: Modifier) {
    val cast = LocalContainer.current.cast
    LazyColumn(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            Column(Modifier.widthIn(max = 520.dp).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                state.current?.let {
                    Thumbnail(it, Modifier.widthIn(max = 320.dp).fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium))
                }
                Text("Speelt op ${state.deviceName}", Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.primary)
                CastControls(state)
            }
        }
        itemsIndexed(state.queue) { index, entry ->
            SongRow(entry, isCurrent = index == state.index) { cast.playAt(index) }
        }
    }
}

/** Hoes, titel en knoppen. Met [fillHeight] neemt de hoes alle ruimte die overblijft. */
@Composable
private fun Player(
    song: NasEntry,
    state: MusicState,
    music: MusicController,
    big: Boolean,
    modifier: Modifier = Modifier,
    coverWidth: Dp = 640.dp,
    fillHeight: Boolean = false,
) {
    Column(
        modifier.padding(horizontal = 24.dp, vertical = if (big) 16.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (big) 12.dp else 8.dp, Alignment.CenterVertically),
    ) {
        val cover = @Composable { m: Modifier -> Thumbnail(song, m.clip(MaterialTheme.shapes.medium)) }
        if (fillHeight) {
            Box(Modifier.weight(1f, fill = false), contentAlignment = Alignment.Center) {
                cover(Modifier.widthIn(max = coverWidth).aspectRatio(1f, matchHeightConstraintsFirst = true))
            }
        } else {
            cover(Modifier.widthIn(max = coverWidth).fillMaxWidth().aspectRatio(1f))
        }
        val titleStyle = if (big) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall
        Text(state.title, style = titleStyle, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(
            state.artist,
            style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center) }
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
            Scrubber(music)
            PlayerButtons(state, music, big)
        }
    }
}

private fun LazyListScope.queue(state: MusicState, music: MusicController) {
    item {
        Text(
            "Wachtrij",
            Modifier.fillMaxWidth().padding(16.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
    }
    itemsIndexed(state.queue) { index, entry ->
        SongRow(entry, isCurrent = index == state.index) { music.playAt(index) }
    }
}
