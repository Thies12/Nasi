package nl.nasi.app.ui.library

import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.data.library.Series
import nl.nasi.app.data.library.Episode
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.library.nextEpisode
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.browse.Chips
import nl.nasi.app.ui.browse.ListLayout
import nl.nasi.app.ui.browse.Section
import nl.nasi.app.ui.browse.SectionedList
import nl.nasi.app.ui.browse.Target
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.albumItem
import nl.nasi.app.ui.browse.songItem
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.PageTitle
import nl.nasi.app.ui.shell.HomeTopBar
import nl.nasi.app.ui.shell.currentShare
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.common.formatTime

@Composable
private fun DetailPage(title: String, speakers: Boolean = true, content: @Composable () -> Unit) {
    Scaffold(topBar = { HomeTopBar(speakers = speakers, back = true) }) { padding ->
        Column(Modifier.padding(padding)) {
            PageTitle(title)
            content()
        }
    }
}

@Composable
private fun Gone() = Message(Icons.Rounded.SearchOff, "Niet gevonden", "Dit staat niet in de gekozen map. Kies bovenaan de andere map.")

@Composable
private fun Head(cover: NasEntry, title: String, lines: String, songs: List<NasEntry>?) {
    val actions = LocalActions.current
    Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Thumbnail(cover, Modifier.widthIn(max = 220.dp).fillMaxWidth(0.6f).aspectRatio(1f).clip(MaterialTheme.shapes.medium))
        Text(title, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(lines, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (songs != null) {
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { actions.playMusic(songs) }) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.padding(end = 6.dp))
                    Text("Afspelen")
                }
                OutlinedButton(onClick = { actions.playMusic(songs, shuffle = true) }) {
                    Icon(Icons.Rounded.Shuffle, null, Modifier.padding(end = 6.dp))
                    Text("Shuffle")
                }
            }
        }
    }
}

private class MusicPage(
    val cover: NasEntry,
    val title: String,
    val lines: String,
    val queue: List<NasEntry>,
    val sections: List<Section>,
)

/** Niet gevonden is ook een uitkomst; null is nog aan het rekenen. */
private class Result<T>(val page: T?)

@Composable
fun ArtistScreen(key: String) {
    val library by LocalContainer.current.library.collectAsStateWithLifecycle()
    val share = currentShare() ?: return
    // Komen er betere gegevens binnen, dan kan de sleutel veranderen: dan zoeken we op een nummer ervan.
    var anchor by rememberSaveable { mutableStateOf<String?>(null) }
    val result = computed("artist-$share", key, library.catalog.artists) {
        val artists = library.forShare(share).catalog.artists
        val artist = artists.firstOrNull { it.key == key }
            ?: artists.firstOrNull { found -> found.tracks.any { it.entry.path.toUriString() == anchor } }
        Result(
            artist?.let {
                val songs = artist.tracks.sortedBy { it.title.lowercase() }
                val queue = songs.map { it.entry }
                val sections = listOfNotNull(
                    Section("Albums", artist.albums.map(::albumItem)).takeIf { it.items.isNotEmpty() },
                    Section("Alle nummers", songs.map { songItem(it, queue) }),
                )
                MusicPage(artist.cover, artist.name, "${songs.size} nummers", queue, sections)
            },
        )
    }
    MusicDetail("Artiest", result) { anchor = it }
}

@Composable
fun AlbumScreen(key: String) {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val share = currentShare() ?: return
    var anchor by rememberSaveable { mutableStateOf<String?>(null) }
    val result = computed("album-$share", key, library.catalog.albums) {
        val albums = library.forShare(share).catalog.albums
        val album = albums.firstOrNull { it.key == key }
            ?: albums.firstOrNull { found -> found.tracks.any { it.entry.path.toUriString() == anchor } }
        Result(
            album?.let {
                val queue = album.tracks.map { it.entry }
                val discs = album.tracks.groupBy { it.disc ?: 1 }
                val lines = listOfNotNull(
                    album.artist, album.year?.toString(), "${queue.size} nummers", album.durationMs?.let(::formatTime),
                ).joinToString(" · ")
                val sections = discs.map { (disc, tracks) ->
                    Section(if (discs.size > 1) "Schijf $disc" else null, tracks.map { songItem(it, queue, number = true) })
                }
                MusicPage(album.cover, album.title, lines, queue, sections)
            },
        )
    }
    // Van een geopend album eerst de gegevens uit de bestanden lezen.
    LaunchedEffect(result?.page?.queue) { result?.page?.let { container.tags.want(it.queue) } }
    MusicDetail("Album", result) { anchor = it }
}

@Composable
private fun MusicDetail(kind: String, result: Result<MusicPage>?, onFound: (String) -> Unit) {
    val page = result?.page
    page?.let { onFound(it.cover.path.toUriString()) }
    DetailPage(page?.title ?: kind) {
        when {
            result == null -> Loading()
            page == null -> Gone()
            else -> SectionedList(
                sections = page.sections,
                layout = ListLayout(),
                top = listOf({ Head(page.cover, page.title, page.lines, page.queue) }),
            )
        }
    }
}

private class SeriesPage(
    val title: String,
    val next: Episode?,
    val seasons: Map<Int, List<UiItem>>,
)

private fun seriesPage(series: Series, progress: Progress): SeriesPage {
    val next = nextEpisode(series, progress.positions.keys, progress.finished)
    val finished = progress.finished.toHashSet()
    val seasons = series.seasons.toSortedMap().mapValues { (_, episodes) ->
        episodes.map { episode ->
            val address = episode.entry.path.toUriString()
            val position = progress.positions[address]
            val state = when {
                position != null -> "Bezig, ${formatTime(position.positionMs)} van ${formatTime(position.durationMs)}"
                address in finished -> "Gezien"
                episode == next -> "Volgende aflevering"
                else -> null
            }
            UiItem(
                key = address,
                title = episode.title?.let { "${episode.number}. $it" } ?: "Aflevering ${episode.number}",
                subtitle = state,
                cover = episode.entry,
                target = Target.File(episode.entry),
                folder = episode.entry.path.parent,
            )
        }
    }
    return SeriesPage(series.title, next, seasons)
}

@Composable
fun SeriesScreen(key: String) {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val progress by container.progressStore.state.collectAsStateWithLifecycle()
    val share = currentShare() ?: return
    val result = computed("series-$share", key, library.catalog.series, progress) {
        Result(library.forShare(share).catalog.series.firstOrNull { it.key == key }?.let { seriesPage(it, progress) })
    }
    val page = result?.page
    DetailPage(page?.title ?: "Serie", speakers = false) {
        if (result == null) return@DetailPage Loading()
        if (page == null) return@DetailPage Gone()
        val next = page.next
        val seasons = page.seasons.keys.toList()
        var chosen by rememberSaveable { mutableIntStateOf(next?.season ?: seasons.first()) }
        val season = if (chosen in seasons) chosen else seasons.first()
        Chips(seasons.map { "Seizoen $it" }, seasons.indexOf(season)) { chosen = seasons[it] }
        val top: List<@Composable () -> Unit> = if (next == null) emptyList() else listOf({
            val actions = LocalActions.current
            Button(onClick = { actions.open(next.entry) }, Modifier.padding(16.dp)) {
                Icon(Icons.Rounded.PlayArrow, null, Modifier.padding(end = 6.dp))
                Text("Verder: seizoen ${next.season}, aflevering ${next.number}")
            }
        })
        SectionedList(listOf(Section(null, page.seasons.getValue(season))), ListLayout(), top = top)
    }
}
