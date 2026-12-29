package nl.nasi.app.ui.files

import nl.nasi.app.ui.common.WithScrollbar
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.library.FileGroup
import nl.nasi.app.data.library.fileGroups
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.ui.browse.LocalScrollTop
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.home.Fetching
import nl.nasi.app.ui.home.HomeHeader
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.RecentRow
import nl.nasi.app.ui.home.ScanError
import nl.nasi.app.ui.shell.HomeTopBar
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.shell.rootFor
import nl.nasi.app.ui.theme.gridPaper
import nl.nasi.app.ui.update.UpdateBanner

private const val MOST_SHOWN = 12
private val TILE = 168.dp

/** Wat er op het tabblad Bestanden staat. */
private class FilesContent(val counts: List<Pair<FileGroup, Int>>, val added: List<NasEntry>, val all: Set<NasEntry>)

private fun filesContent(documents: List<NasEntry>): FilesContent {
    val groups = fileGroups(documents)
    val all = groups.values.flatten()
    return FilesContent(
        groups.map { (group, files) -> group to files.size },
        all.sortedByDescending { it.modified }.take(MOST_SHOWN),
        all.toHashSet(),
    )
}

/** Het tabblad Bestanden: tegels per soort, wat onlangs geopend of toegevoegd is, en de weg naar de mappen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen() {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    val error by container.mediaIndex.error.collectAsStateWithLifecycle()
    val progress by container.progressStore.state.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val shared by container.showShared.collectAsStateWithLifecycle()
    val root = account?.rootFor(shared) ?: return
    val content = computed("files-${root.share}", library.catalog.documents) {
        filesContent(library.forShare(root.share).catalog.documents)
    }

    Column(Modifier.fillMaxSize().gridPaper()) {
        HomeTopBar(speakers = false)
        PullToRefreshBox(
            isRefreshing = false,
            onRefresh = { container.mediaIndex.refresh() },
            modifier = Modifier.weight(1f),
        ) {
            if (content == null) {
                Loading()
                return@PullToRefreshBox
            }
            val actions = LocalActions.current
            BoxWithConstraints(Modifier.fillMaxSize()) {
                FilesList(content, progress, scanning != null, error, maxWidth) { actions.openFolder(root) }
            }
        }
    }
}

@Composable
private fun FilesList(
    content: FilesContent,
    progress: Progress,
    scanning: Boolean,
    error: String?,
    width: Dp,
    onFolders: () -> Unit,
) {
    val actions = LocalActions.current
    val list = rememberLazyListState()
    val scrollTop = LocalScrollTop.current
    LaunchedEffect(scrollTop) { scrollTop.collect { list.animateScrollToItem(0) } }
    val columns = (width / TILE).toInt().coerceAtLeast(2)
    val opened = progress.recent.filter { it in content.all }.take(MOST_SHOWN)
    WithScrollbar(list) { place ->
        LazyColumn(place.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
            item { UpdateBanner() }
            if (error != null) item { ScanError(error) }
            item { HomeHeader(HomeKind.FILES, pills = false) }
            if (content.counts.isEmpty()) {
                item { if (scanning) Fetching() else Text("Hier staan nog geen bestanden.", Modifier.padding(16.dp)) }
            }
            items(content.counts.chunked(columns)) { row -> TileRow(row, columns) { actions.openPage(Routes.files(it)) } }
            if (opened.isNotEmpty()) item { RecentRow(opened, progress, emptyMap()) }
            if (content.added.isNotEmpty()) item { RecentRow(content.added, progress, emptyMap(), "Net toegevoegd") }
            item {
                OutlinedButton(onClick = onFolders, Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 48.dp)) {
                    Text("Alle mappen")
                }
            }
        }
    }
}
