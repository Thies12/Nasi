package nl.nasi.app.ui.home

import nl.nasi.app.ui.common.WithScrollbar
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.ui.browse.LocalScrollTop
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.common.isWide
import nl.nasi.app.ui.shell.HomeTopBar
import nl.nasi.app.ui.shell.currentShare
import nl.nasi.app.ui.theme.gridPaper
import nl.nasi.app.ui.update.UpdateBanner

/** Wat er op het scherm staat. */
private class HomeContent(val shelves: List<FolderShelf>, val recent: List<NasEntry>, val progress: Progress)

/** Het hoofdscherm van Muziek: mappen van jezelf of van samen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    val error by container.mediaIndex.error.collectAsStateWithLifecycle()
    val progress by container.progressStore.state.collectAsStateWithLifecycle()
    val caseViews by container.uiPrefs.caseViews.collectAsStateWithLifecycle()
    val share = currentShare() ?: return
    val catalog = library.catalog
    // Per share een eigen uitkomst, zodat bij het wisselen nooit de andere mappen blijven staan.
    val shelves = computed("home-$share", catalog) { homeShelves(catalog, share) }

    Column(Modifier.fillMaxSize().gridPaper()) {
        HomeTopBar()
        // Als cd's: geen lijst en niet omlaag trekken, want verticaal slepen is bladeren.
        if (HomeKind.MUSIC in caseViews && !shelves.isNullOrEmpty()) {
            CaseHome(HomeKind.MUSIC, share, catalog, error, Modifier.weight(1f))
            return@Column
        }
        PullToRefreshBox(
            isRefreshing = false,
            onRefresh = { container.mediaIndex.refresh() },
            modifier = Modifier.weight(1f),
        ) {
            if (shelves == null) {
                Loading()
                return@PullToRefreshBox
            }
            val content = HomeContent(shelves, recentFor(progress, share, FileKind.AUDIO), progress)
            if (shelves.isEmpty() && content.recent.isEmpty() && scanning == null) {
                NothingFound(error)
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val wide = maxWidth.takeIf { isWide(maxWidth, maxHeight) }
                    Shelves(content, scanning != null, error, wide)
                }
            }
        }
    }
}

@Composable
private fun NothingFound(error: String?) {
    val container = LocalContainer.current
    Column(Modifier.fillMaxSize()) {
        UpdateBanner()
        HomeHeader(HomeKind.MUSIC)
        if (error != null) {
            ErrorMessage(error, Modifier.weight(1f)) { container.mediaIndex.refresh() }
        } else {
            HomeEmpty(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Shelves(content: HomeContent, scanning: Boolean, error: String?, wide: Dp?) {
    val list = rememberLazyListState()
    val scrollTop = LocalScrollTop.current
    LaunchedEffect(scrollTop) { scrollTop.collect { list.animateScrollToItem(0) } }
    val columns = wide?.let(::shelfColumns) ?: 0
    val lines = remember(content.shelves, columns) {
        if (columns == 0) emptyList() else packShelves(content.shelves.map { it.items.size }, columns)
    }
    WithScrollbar(list) { place ->
        LazyColumn(place.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            item { UpdateBanner() }
            if (error != null) item { ScanError(error) }
            item { HomeHeader(HomeKind.MUSIC) }
            if (content.recent.isNotEmpty()) item { RecentRow(content.recent, content.progress, emptyMap()) }
            if (content.shelves.isEmpty() && scanning) {
                item { Fetching() }
                item { RootButtons() }
            }
            if (wide == null) {
                items(content.shelves, key = { it.key }) { ShelfSection(it) }
            } else {
                items(lines, key = { content.shelves[it.first().index].key }) { line ->
                    ShelfLine(line, content.shelves, wide, columns)
                }
            }
        }
    }
}
