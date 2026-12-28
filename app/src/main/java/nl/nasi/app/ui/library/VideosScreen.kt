package nl.nasi.app.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.browse.BrowsePage
import nl.nasi.app.ui.browse.Chip
import nl.nasi.app.ui.browse.ListLayout
import nl.nasi.app.ui.browse.Sort
import nl.nasi.app.ui.browse.foldersOf
import nl.nasi.app.ui.browse.seriesItem
import nl.nasi.app.ui.browse.videoItem

private val WIDE = ListLayout(tile = 160.dp, ratio = 16f / 9f)

private val CHIPS = listOf(
    Chip("Films", { listOf(it.films, it.posters) }, WIDE) { catalog, _ ->
        catalog.films.map { videoItem(it, catalog.posters[it.entry.path]) }
    },
    Chip("Series", { listOf(it.series, it.posters) }, WIDE) { catalog, _ ->
        catalog.series.map { seriesItem(it, catalog.posters[it.cover.path]) }
    },
    Chip("Eigen video's", { listOf(it.homeVideos, it.posters) }, WIDE, listOf(Sort.ADDED, Sort.NAME, Sort.OPENED)) { catalog, _ ->
        catalog.homeVideos.map { videoItem(it, catalog.posters[it.entry.path]) }
    },
    Chip("Mappen", { listOf(it.videos, it.series) }) { catalog, account ->
        val files = catalog.videos.map { it.entry } + catalog.series.flatMap { series -> series.episodes.map { it.entry } }
        foldersOf(files, account, "video", "video's")
    },
)

@Composable
fun VideosScreen(initial: Int = 0) = BrowsePage("Video's", CHIPS, initial, back = true)
