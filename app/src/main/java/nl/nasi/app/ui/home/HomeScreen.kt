package nl.nasi.app.ui.home

import androidx.compose.foundation.lazy.LazyListScope
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.common.isWide
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.library.galleryPhotos
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.settings.Progress
import nl.nasi.app.ui.browse.LocalScrollTop
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.LocalRackCount
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.rack.RackView
import nl.nasi.app.ui.rack.rackItems
import nl.nasi.app.ui.shell.HomeTopBar
import nl.nasi.app.ui.theme.gridPaper
import nl.nasi.app.ui.update.UpdateBanner

/** Wat er op een hoofdscherm staat. */
private class HomeContent(
    val kind: HomeKind,
    val shelves: List<FolderShelf>,
    val recent: List<NasEntry>,
    val progress: Progress,
    val posters: Map<NasPath, NasEntry>,
    val extras: Extras,
    /** Bij Film: de thuisvideo's in beeld in plaats van films en series. */
    val home: Boolean,
)

/** Waarmee Bestanden op een breed scherm gevuld wordt als er weinig mappen zijn. */
private class Extras(
    val photos: List<NasEntry> = emptyList(),
    val origin: Origin = Origin.PHOTOS_PERSONAL,
    val added: List<NasEntry> = emptyList(),
)

private const val MOST_PHOTOS = 24
private const val MOST_ADDED = 12
private const val FEW_LINES = 2

private fun extrasOf(catalog: Catalog, share: String, origin: Origin) = Extras(
    photos = galleryPhotos(catalog, share).take(MOST_PHOTOS).map { it.entry },
    origin = origin,
    added = catalog.documents.filter { it.path.share == share }.sortedByDescending { it.modified }.take(MOST_ADDED),
)

/** Het hoofdscherm voor muziek, film of bestanden: mappen van jezelf of van samen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(kind: HomeKind) {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    val error by container.mediaIndex.error.collectAsStateWithLifecycle()
    val progress by container.progressStore.state.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val caseViews by container.uiPrefs.caseViews.collectAsStateWithLifecycle()
    val shared by container.showShared.collectAsStateWithLifecycle()
    val current = account ?: return
    val share = (current.sharedRoot?.takeIf { shared } ?: current.personalRoot).share
    val catalog = library.catalog
    var homeChosen by rememberSaveable { mutableStateOf(false) }
    val groups = if (kind != HomeKind.FILM) null else computed("groups-$share", catalog) { filmGroups(catalog, share) }
    val home = groups?.showHome(homeChosen) == true
    // Per share een eigen uitkomst, zodat bij het wisselen nooit de andere mappen blijven staan.
    val shelves = computed("home-$kind-$share-$home", catalog) { homeShelves(catalog, share, kind, home) }

    val origin = if (share == current.personalShare) Origin.PHOTOS_PERSONAL else Origin.PHOTOS_SHARED
    val extras = if (kind != HomeKind.FILES) Extras()
    else computed("extra-$share", catalog) { extrasOf(catalog, share, origin) } ?: Extras()

    Column(Modifier.fillMaxSize().gridPaper()) {
        HomeTopBar(speakers = kind != HomeKind.FILM)
        if (kind == HomeKind.FILM) {
            // Eerst weten wat er is, anders staan de twee soorten even door elkaar.
            if (groups == null) {
                Loading()
                return@Column
            }
            FilmGroupSwitch(groups, home) { homeChosen = it }
        }
        // Als cd's of banden: geen lijst en niet omlaag trekken, want verticaal slepen is bladeren.
        if (!home && kind in caseViews && !shelves.isNullOrEmpty()) {
            CaseHome(kind, share, catalog, error, Modifier.weight(1f))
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
            val recent = recentFor(progress, share, kind, groups?.paths(home))
            val content = HomeContent(kind, shelves, recent, progress, catalog.posters, extras, home)
            if (shelves.isEmpty() && content.recent.isEmpty() && scanning == null) {
                NothingFound(kind, error)
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val wide = maxWidth.takeIf { isWide(maxWidth, maxHeight) }
                    // Elke helft onthoudt zijn eigen plek in de lijst.
                    key(home) { Shelves(content, scanning != null, error, wide) }
                }
            }
        }
    }
}

@Composable
private fun CaseHome(
    kind: HomeKind,
    share: String,
    catalog: Catalog,
    error: String?,
    modifier: Modifier,
) {
    val items = computed("rack-$kind-$share", catalog) { rackItems(catalog, share, kind) }
    CountRack()
    Column(modifier.fillMaxWidth()) {
        UpdateBanner()
        if (error != null) ScanError(error)
        HomeHeader(kind, pills = false)
        when {
            items == null -> Loading()
            items.isEmpty() -> HomeEmpty(Modifier.weight(1f))
            else -> RackView(kind, share, items, Modifier.weight(1f))
        }
    }
}

/** Meldt de bak aan zolang hij in beeld staat. */
@Composable
private fun CountRack() {
    val racks = LocalRackCount.current
    DisposableEffect(racks) {
        racks.intValue++
        onDispose { racks.intValue-- }
    }
}

@Composable
private fun NothingFound(kind: HomeKind, error: String?) {
    val container = LocalContainer.current
    Column(Modifier.fillMaxSize()) {
        UpdateBanner()
        HomeHeader(kind)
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
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
        item { UpdateBanner() }
        if (error != null) item { ScanError(error) }
        item { HomeHeader(content.kind, home = content.home) }
        if (content.recent.isNotEmpty()) item { RecentRow(content.recent, content.progress, content.posters) }
        if (content.shelves.isEmpty() && scanning) {
            item { Fetching() }
            item { RootButtons() }
        }
        if (wide == null) {
            items(content.shelves, key = { it.key }) { ShelfSection(it, content.kind) }
        } else {
            items(lines, key = { content.shelves[it.first().index].key }) { line ->
                ShelfLine(line, content.shelves, content.kind, wide, columns)
            }
            if (content.kind == HomeKind.FILES && lines.size <= FEW_LINES) extraItems(content, wide)
        }
    }
}

private fun LazyListScope.extraItems(content: HomeContent, width: Dp) {
    val extras = content.extras
    if (extras.photos.isNotEmpty()) item(key = "photos") { LatestPhotos(extras.photos, extras.origin, width) }
    if (extras.added.isNotEmpty()) {
        item(key = "added") { RecentRow(extras.added, content.progress, content.posters, "Net toegevoegd") }
    }
}
