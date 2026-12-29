package nl.nasi.app.ui.open

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import nl.nasi.app.data.library.Track
import nl.nasi.app.data.library.UNKNOWN_ARTIST
import nl.nasi.app.data.library.normalize
import nl.nasi.app.data.library.trackOf
import nl.nasi.app.data.media.Thumb
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.formatTime
import nl.nasi.app.ui.rack.NameCard
import nl.nasi.app.ui.rack.albumTitle
import nl.nasi.app.ui.rack.artistOf
import nl.nasi.app.ui.theme.SongDivider
import nl.nasi.app.ui.theme.Tint

/** Groter lettertype of een laag scherm: dan schuift de kop mee met de lijst, zodat niets klemt. */
private const val BIG_FONT = 1.3f
private val LOW = 520.dp

private class AlbumHead(val artist: String, val album: String, val info: String, val cover: NasEntry)

/** Speelt vanaf een nummer, of alles geschud. */
private typealias Play = (start: Int, shuffle: Boolean) -> Unit

/** Een geopende cd: hoes en gegevens bovenaan (of links), daaronder alle nummers. */
@Composable
internal fun AlbumPage(folder: NasPath, title: String, files: List<NasEntry>, tint: Tint, arc: PlayArcState) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val tags by container.tags.tags.collectAsStateWithLifecycle()
    LaunchedEffect(files) { container.tags.want(files) }
    val tracks = remember(files, tags) { files.map { trackOf(it, tags[it.path.toUriString()]) } }
    val head = remember(tracks, title) { headOf(folder, title, tracks) }
    val playing = playingPath()
    val play: Play = { start, shuffle -> arc.grow { actions.playMusic(files, start, shuffle) } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val top = maxHeight * 0.33f
        if (maxWidth > maxHeight) {
            val side = minOf(maxWidth * 0.3f, maxHeight * 0.5f)
            Row(Modifier.fillMaxSize()) {
                SideHead(head, tint, side, play, Modifier.weight(0.38f).fillMaxHeight())
                Songs(tracks, head.artist, playing, tint, play, Modifier.weight(0.62f).fillMaxHeight())
            }
        } else {
            val art = minOf(maxWidth * 0.38f, top - 24.dp)
            val header = @Composable { TopHead(head, tint, art, play, Modifier.heightIn(min = top)) }
            if (LocalDensity.current.fontScale > BIG_FONT || maxHeight < LOW) {
                Songs(tracks, head.artist, playing, tint, play, Modifier.fillMaxSize(), header)
            } else {
                Column(Modifier.fillMaxSize()) {
                    header()
                    Songs(tracks, head.artist, playing, tint, play, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

private fun headOf(folder: NasPath, title: String, tracks: List<Track>): AlbumHead {
    val artist = artistOf(tracks)
    val count = if (tracks.size == 1) "1 nummer" else "${tracks.size} nummers"
    // De duur alleen als die van elk nummer bekend is.
    val total = tracks.takeIf { all -> all.all { it.durationMs != null } }?.sumOf { it.durationMs!! }
    val info = listOfNotNull(count, total?.let(::playLength)).joinToString(" · ")
    return AlbumHead(artist, albumTitle(folder.name, title, tracks), info, tracks.first().entry)
}

/** "52 min" of "1 u 12 min". */
private fun playLength(millis: Long): String {
    val minutes = ((millis + 30_000) / 60_000).coerceAtLeast(1)
    return if (minutes < 60) "$minutes min" else "${minutes / 60} u ${minutes % 60} min"
}

/** Wat nu speelt, op de tv of hier. */
@Composable
private fun playingPath(): NasPath? {
    val container = LocalContainer.current
    val flow = remember(container) {
        combine(container.music.state, container.cast.state) { here, tv ->
            if (tv.connected) tv.current?.path else here.current?.path
        }.distinctUntilChanged()
    }
    val path by flow.collectAsStateWithLifecycle(null)
    return path
}

@Composable
private fun TopHead(head: AlbumHead, tint: Tint, art: Dp, play: Play, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Art(head, tint, art)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { Words(head, tint, play) }
    }
}

@Composable
private fun SideHead(head: AlbumHead, tint: Tint, art: Dp, play: Play, modifier: Modifier) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Art(head, tint, art, Modifier.align(Alignment.CenterHorizontally))
        Words(head, tint, play)
    }
}

@Composable
private fun Art(head: AlbumHead, tint: Tint, size: Dp, modifier: Modifier = Modifier) {
    val unknown = head.artist == UNKNOWN_ARTIST
    Box(modifier.size(size).clip(RoundedCornerShape(8.dp))) {
        val width = with(LocalDensity.current) { size.toPx() }
        NameCard(if (unknown) head.album else head.artist, if (unknown) "" else head.album, tint, width)
        AsyncImage(Thumb(head.cover), contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Artiest groot, album eronder, dan de knoppen. Zonder artiest is het album de kop. */
@Composable
private fun Words(head: AlbumHead, tint: Tint, play: Play) {
    val unknown = head.artist == UNKNOWN_ARTIST
    Text(
        if (unknown) head.album else head.artist,
        Modifier.semantics { heading() },
        color = tint.on,
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    if (!unknown) {
        Text(head.album, color = tint.on, style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
    Text(head.info, color = tint.on, style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        val colors = ButtonDefaults.buttonColors(containerColor = tint.on, contentColor = tint.base)
        Button(onClick = { play(0, false) }, Modifier.heightIn(min = 48.dp), colors = colors) {
            Icon(Icons.Rounded.PlayArrow, null, Modifier.padding(end = 4.dp))
            Text("Afspelen")
        }
        IconButton(onClick = { play(0, true) }, Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Shuffle, "Shuffle afspelen", tint = tint.on)
        }
    }
}

@Composable
private fun Songs(
    tracks: List<Track>,
    albumArtist: String,
    playing: NasPath?,
    tint: Tint,
    play: Play,
    modifier: Modifier,
    header: (@Composable () -> Unit)? = null,
) {
    val main = normalize(albumArtist)
    LazyColumn(modifier) {
        if (header != null) item(key = "kop") { header() }
        itemsIndexed(tracks, key = { _, track -> track.entry.path.toUriString() }) { index, track ->
            val other = track.artist?.takeIf { normalize(it) != main }
            if (index > 0) SongDivider(tint.on, start = 52.dp)
            SongLine(track, track.number ?: (index + 1), other, track.entry.path == playing, tint) { play(index, false) }
        }
    }
}

@Composable
private fun SongLine(track: Track, number: Int, artist: String?, here: Boolean, tint: Tint, onClick: () -> Unit) {
    val weight = if (here) FontWeight.Bold else FontWeight.Normal
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (here) tint.on.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClickLabel = "Afspelen", onClick = onClick)
            .semantics {
                selected = here
                if (here) stateDescription = "Speelt nu"
            }
            .heightIn(min = 60.dp)
            .padding(end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).height(32.dp).background(if (here) tint.on else Color.Transparent))
        Text("$number", Modifier.widthIn(min = 48.dp).padding(start = 12.dp, end = 8.dp), color = tint.on, style = MaterialTheme.typography.labelLarge)
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = tint.on,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = weight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (artist != null) {
                Text(artist, color = tint.on, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        track.durationMs?.let {
            Text(formatTime(it), Modifier.padding(start = 12.dp), color = tint.on, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
