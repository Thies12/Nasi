package nl.nasi.app.ui.library

import nl.nasi.app.ui.common.PosterCard
import nl.nasi.app.ui.common.AppActions
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NasAccount
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NaturalOrder
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.music.SongRow

/** Muziek per map. */
@Composable
fun MusicScreen() {
    val actions = LocalActions.current
    val account by LocalContainer.current.account.collectAsStateWithLifecycle()
    val music by LocalContainer.current.music.state.collectAsStateWithLifecycle()
    LibraryScaffold("Muziek", FileKind.AUDIO, Icons.Rounded.LibraryMusic) { entries, _ ->
        val folders = entries.groupBy { it.path.parent!! }
            .toList()
            .sortedWith(compareBy(NaturalOrder) { it.first.name })
            .map { (folder, songs) -> folder to songs.sortedWith(compareBy(NaturalOrder, NasEntry::name)) }
        val all = folders.flatMap { it.second }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth >= 600.dp) {
                AlbumGrid(folders, all, columns = (maxWidth / 180.dp).toInt())
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    item { PlayButtons(all) }
                    folders.forEach { (folder, songs) -> album(folder, songs, account, music.current, actions) }
                }
            }
        }
    }
}

/** Kop van een map met zijn nummers eronder. */
private fun LazyListScope.album(
    folder: NasPath,
    songs: List<NasEntry>,
    account: NasAccount?,
    current: NasEntry?,
    actions: AppActions,
) {
    item(key = folder.toUriString()) {
        Row(
            Modifier.padding(start = 16.dp, end = 8.dp, top = 20.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                folder.displayName(account),
                Modifier.weight(1f).clickable { actions.openFolder(folder) }.padding(vertical = 8.dp)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            OutlinedButton(onClick = { actions.playMusic(songs) }) { Text("Speel map") }
        }
    }
    items(songs, key = { it.path.toUriString() }) { song ->
        SongRow(song, isCurrent = current?.path == song.path) { actions.playMusic(songs, songs.indexOf(song)) }
    }
}

/** Mappen als albums naast elkaar; tik op een album en de nummers klappen eronder open. */
@Composable
private fun AlbumGrid(folders: List<Pair<NasPath, List<NasEntry>>>, all: List<NasEntry>, columns: Int) {
    val actions = LocalActions.current
    val account by LocalContainer.current.account.collectAsStateWithLifecycle()
    val music by LocalContainer.current.music.state.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { PlayButtons(all) }
        folders.chunked(columns).forEach { row ->
            item {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    row.forEach { (folder, songs) ->
                        val key = folder.toUriString()
                        PosterCard(
                            entry = songs.first(),
                            ratio = 1f,
                            onClick = { open = if (open == key) null else key },
                            modifier = Modifier.weight(1f),
                            title = folder.displayName(account),
                            subtitle = if (songs.size == 1) "1 nummer" else "${songs.size} nummers",
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            row.firstOrNull { it.first.toUriString() == open }?.let { (folder, songs) ->
                album(folder, songs, account, music.current, actions)
            }
        }
    }
}

@Composable
private fun PlayButtons(songs: List<NasEntry>) {
    val actions = LocalActions.current
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = { actions.playMusic(songs) }) {
            Icon(Icons.Rounded.PlayArrow, null, Modifier.padding(end = 6.dp).size(20.dp))
            Text("Alles afspelen")
        }
        OutlinedButton(onClick = { actions.playMusic(songs, shuffle = true) }) {
            Icon(Icons.Rounded.Shuffle, null, Modifier.padding(end = 6.dp).size(20.dp))
            Text("Shuffle")
        }
    }
}
