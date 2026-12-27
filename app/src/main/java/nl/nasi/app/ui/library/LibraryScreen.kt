package nl.nasi.app.ui.library

import androidx.compose.runtime.Composable
import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.ui.browse.BrowsePage
import nl.nasi.app.ui.browse.Chip
import nl.nasi.app.ui.browse.Sort
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.albumItem
import nl.nasi.app.ui.browse.artistItem
import nl.nasi.app.ui.browse.foldersOf
import nl.nasi.app.ui.browse.seriesItem
import nl.nasi.app.ui.browse.videoItem

private val KINDS = listOf("Alles", "Artiesten", "Albums", "Series", "Films", "Fotoalbums", "Mappen")

private fun collection(kind: Int, catalog: Catalog, account: NasAccount?): List<UiItem> = when (kind) {
    1 -> catalog.artists.map(::artistItem)
    2 -> catalog.albums.map(::albumItem)
    3 -> catalog.series.map(::seriesItem)
    4 -> catalog.films.map(::videoItem)
    5 -> foldersOf(catalog.photos.map { it.entry }, account, "foto", "foto's", preview = true)
        .map { it.copy(key = "album-${it.key}") }
    6 -> foldersOf(catalog.documents, account, "bestand", "bestanden")
    else -> (1..5).flatMap { collection(it, catalog, account) }
}

private fun source(kind: Int, catalog: Catalog): Any = when (kind) {
    1 -> catalog.artists
    2 -> catalog.albums
    3 -> catalog.series
    4 -> catalog.films
    5 -> catalog.photos
    6 -> catalog.documents
    else -> (1..5).map { source(it, catalog) }
}

private val CHIPS = KINDS.mapIndexed { kind, label ->
    Chip(label, { source(kind, it) }, sorts = listOf(Sort.OPENED, Sort.ADDED, Sort.NAME), switchable = true) { catalog, account ->
        collection(kind, catalog, account)
    }
}

/** Alles wat je verzameld hebt in één lijst, zoals een bibliotheek. */
@Composable
fun LibraryScreen() = BrowsePage("Bibliotheek", CHIPS)
