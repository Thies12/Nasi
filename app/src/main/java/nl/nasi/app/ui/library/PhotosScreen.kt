package nl.nasi.app.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.library.inShare
import nl.nasi.app.ui.browse.BrowsePage
import nl.nasi.app.ui.browse.Chip
import nl.nasi.app.ui.browse.ListLayout
import nl.nasi.app.ui.browse.foldersOf
import nl.nasi.app.ui.browse.photoSections
import nl.nasi.app.ui.browse.share
import nl.nasi.app.ui.common.Origin

private val ShareFilter.origin: Origin
    get() = when (this) {
        ShareFilter.ALL -> Origin.PHOTOS_ALL
        ShareFilter.PERSONAL -> Origin.PHOTOS_PERSONAL
        ShareFilter.SHARED -> Origin.PHOTOS_SHARED
    }

/** Tijdlijn per maand, of per map als album. */
private val CHIPS = listOf(
    Chip(
        "Tijdlijn",
        { it.photos },
        ListLayout(tile = 112.dp, titles = false),
        sections = { catalog, account, filter ->
            photoSections(catalog.photos.inShare(filter.share(account)), filter.origin)
        },
        resizable = true,
    ),
    Chip("Albums", { it.photos }, ListLayout(tile = 150.dp)) { catalog, account ->
        foldersOf(catalog.photos.map { it.entry }, account, "foto", "foto's", preview = true)
    },
)

@Composable
fun PhotosScreen(initial: Int = 0) = BrowsePage("Foto's", CHIPS, initial, back = true)
