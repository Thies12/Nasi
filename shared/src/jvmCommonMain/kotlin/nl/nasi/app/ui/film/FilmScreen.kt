package nl.nasi.app.ui.film

import nl.nasi.app.ui.common.RowArrows
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.ui.browse.Chips
import nl.nasi.app.ui.browse.ListLayout
import nl.nasi.app.ui.browse.Section
import nl.nasi.app.ui.browse.SectionedList
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.home.CaseHome
import nl.nasi.app.ui.home.Fetching
import nl.nasi.app.ui.home.HomeHeader
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.RecentRow
import nl.nasi.app.ui.home.ScanError
import nl.nasi.app.ui.home.recentFor
import nl.nasi.app.ui.shell.HomeTopBar
import nl.nasi.app.ui.shell.currentShare
import nl.nasi.app.ui.theme.gridPaper
import nl.nasi.app.ui.update.UpdateBanner

private val POSTERS = ListLayout(tile = 104.dp, titles = false, gap = 10.dp)

/** Het tabblad Film: alleen films en series van de gekozen share. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilmScreen() {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    val error by container.mediaIndex.error.collectAsStateWithLifecycle()
    val progress by container.progressStore.state.collectAsStateWithLifecycle()
    val caseViews by container.uiPrefs.caseViews.collectAsStateWithLifecycle()
    val share = currentShare() ?: return
    var sort by rememberSaveable { mutableStateOf(FilmSort.NAME) }
    val content = computed("film-$share", library, sort) { filmContent(library.forShare(share).catalog, sort) }
    val list = rememberLazyListState()

    Column(Modifier.fillMaxSize().gridPaper()) {
        HomeTopBar(speakers = false)
        if (content != null && !content.empty && HomeKind.FILM in caseViews) {
            CaseHome(HomeKind.FILM, share, library.catalog, error, Modifier.weight(1f))
            return@Column
        }
        PullToRefreshBox(
            isRefreshing = false,
            onRefresh = { container.mediaIndex.refresh() },
            modifier = Modifier.weight(1f),
        ) {
            when {
                content == null -> Loading()
                content.empty -> NoFilms(content.ownVideos, scanning != null, error)
                else -> FilmList(content, progress, share, sort, list, error) { sort = it }
            }
        }
    }
}

@Composable
private fun FilmList(
    content: FilmContent,
    progress: Progress,
    share: String,
    sort: FilmSort,
    state: LazyListState,
    error: String?,
    onSort: (FilmSort) -> Unit,
) {
    val recent = recentFor(progress, share, FileKind.VIDEO, content.paths)
    val top = listOfNotNull<@Composable () -> Unit>(
        { UpdateBanner() },
        error?.let { { ScanError(it) } },
        { HomeHeader(HomeKind.FILM, pills = false) },
        if (recent.isEmpty()) null else ({ RecentRow(recent, progress, content.posters, "Verder kijken") }),
        if (content.series.isEmpty()) null else ({ SeriesRow(content) }),
        if (content.films.isEmpty()) null else ({ FilmsHeading(sort, onSort) }),
    )
    SectionedList(
        if (content.films.isEmpty()) emptyList() else listOf(Section(null, content.films)),
        POSTERS,
        state = state,
        top = top,
        cell = { item, modifier -> PosterCell(item, content.videos[item.key].orEmpty(), modifier) },
        scrollLabel = { scrollLabel(it, sort) },
    )
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}

@Composable
private fun SeriesRow(content: FilmContent) {
    Column {
        Heading("Series")
        val row = rememberLazyListState()
        RowArrows(row) {
            LazyRow(
                state = row,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(content.series, key = { it.key }) { item ->
                    PosterCell(item, content.videos[item.key].orEmpty(), Modifier.width(112.dp))
                }
            }
        }
    }
}

@Composable
private fun FilmsHeading(sort: FilmSort, onSort: (FilmSort) -> Unit) {
    Column {
        Heading("Films")
        Chips(FilmSort.entries.map { it.label }, sort.ordinal) { onSort(FilmSort.entries[it]) }
    }
}

/** Geen films of series: nog aan het zoeken, of de eigen video's staan bij Foto's. */
@Composable
private fun NoFilms(ownVideos: Boolean, scanning: Boolean, error: String?) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val shared by container.showShared.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        UpdateBanner()
        if (error != null) ScanError(error)
        HomeHeader(HomeKind.FILM, pills = false)
        if (scanning) {
            Fetching()
            return@Column
        }
        val button = if (shared) "Eigen video's staan bij Foto's" else "Je eigen video's staan bij Foto's"
        Message(
            Icons.Rounded.Movie,
            if (shared) "Geen films in Gezamenlijk" else "Geen films in je map",
            "Hier staan films en series.",
            Modifier.weight(1f),
            button = button.takeIf { ownVideos },
            onButton = { actions.openTab(HomeKind.PHOTOS) },
        )
    }
}
