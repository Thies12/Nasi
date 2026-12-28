package nl.nasi.app.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.browse.BrowsePage
import nl.nasi.app.ui.browse.Chip
import nl.nasi.app.ui.browse.ListLayout
import nl.nasi.app.ui.browse.albumByArtistItem
import nl.nasi.app.ui.browse.artistItem
import nl.nasi.app.ui.browse.foldersOf
import nl.nasi.app.ui.browse.songItem

private val CHIPS = listOf(
    Chip("Artiesten", { it.artists }, ListLayout(tile = 104.dp)) { catalog, _ -> catalog.artists.map(::artistItem) },
    Chip("Albums", { it.albums }, ListLayout(tile = 150.dp)) { catalog, _ -> catalog.albums.map(::albumByArtistItem) },
    Chip("Nummers", { it.tracks }) { catalog, _ ->
        // De hele lijst is de wachtrij; vanaf het aangetikte nummer.
        val queue = catalog.tracks.sortedBy { it.title.lowercase() }.map { it.entry }
        catalog.tracks.map { songItem(it, queue) }
    },
    Chip("Mappen", { it.tracks }) { catalog, account ->
        foldersOf(catalog.tracks.map { it.entry }, account, "nummer", "nummers")
    },
)

@Composable
fun MusicScreen(initial: Int = 0) = BrowsePage("Muziek", CHIPS, initial, back = true)
