package nl.nasi.app.ui.folder

import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.shell.Routes
import androidx.compose.material.icons.rounded.Search
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.nasi.app.data.nas.isReadOnly
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.home.KindMenuButton

/** Of het overzicht in of onder [folder] video's kent; dan valt er films of thuisvideo's te kiezen. */
@Composable
private fun hasVideos(folder: NasPath): Boolean {
    val library by LocalContainer.current.library.collectAsStateWithLifecycle()
    val catalog = library.catalog
    return computed("videos:${folder.toUriString()}", catalog) {
        val inside = folder.path + "/"
        fun under(path: NasPath) = path.share == folder.share && path.path.startsWith(inside)
        catalog.videos.any { under(it.entry.path) } ||
            catalog.series.any { series -> series.episodes.any { under(it.entry.path) } }
    } == true
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderScreen(folder: NasPath, onChanged: () -> Unit) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val model = viewModel { FolderViewModel(container, folder) }
    val state by model.state.collectAsStateWithLifecycle()
    val view by container.uiPrefs.folderView.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    var newFolder by rememberSaveable { mutableStateOf(false) }
    var details by remember { mutableStateOf<NasEntry?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val sorted = state.entries?.let { found -> computed("folder", found, view.sort) { found.sortedBy(view.sort) } }
    val entries = sorted.orEmpty()
    val selecting = state.selected.isNotEmpty()

    BackHandler(enabled = selecting, onBack = model::clearSelection)
    LaunchedEffect(state.notice) {
        state.notice?.let {
            snackbar.showSnackbar(it)
            model.noticeShown()
        }
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            container.transferManager.enqueueUploads(uris, folder)
            actions.showTransfers()
        }
    }
    val events = EntryEvents(
        onClick = { if (!selecting) actions.open(it, entries) else if (!it.isFolder) model.toggle(it) },
        onLongClick = { if (!it.isFolder) model.toggle(it) },
        onOpen = { actions.open(it, entries) },
        onDownload = { actions.download(listOf(it)) },
        onDetails = { details = it },
    )

    Scaffold(
        topBar = {
            if (selecting) {
                TopAppBar(
                    title = { Text("${state.selected.size} gekozen") },
                    navigationIcon = {
                        IconButton(onClick = model::clearSelection) { Icon(Icons.Rounded.Close, "Selectie stoppen") }
                    },
                    actions = {
                        IconButton(onClick = {
                            actions.download(model.selectedEntries())
                            model.clearSelection()
                        }) { Icon(Icons.Rounded.Download, "Downloaden") }
                    },
                )
            } else {
                NasiTopBar(folder.displayName(account), back = !folder.isRoot, cast = true, search = false) {
                    if (!folder.isRoot && hasVideos(folder)) KindMenuButton(folder)
                    IconButton(onClick = { actions.openPage(Routes.searchIn(folder)) }) {
                        Icon(Icons.Rounded.Search, "Zoek in deze map")
                    }
                }
            }
        },
        floatingActionButton = {
            if (state.canWrite == true && !selecting) {
                ExtendedFloatingActionButton(
                    onClick = { pick.launch(arrayOf("*/*")) },
                    icon = { Icon(Icons.Rounded.Upload, "Uploaden") },
                    text = { Text("Uploaden") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            Breadcrumb(folder)
            FolderToolbar(view, state.canWrite == true, container.uiPrefs::set) { newFolder = true }
            if (state.canWrite == false) {
                Text(
                    if (account?.isReadOnly() == true) "Testversie: alleen kijken." else "Alleen de beheerder kan hier iets toevoegen.",
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PullToRefreshBox(
                isRefreshing = state.loading && state.entries != null,
                onRefresh = {
                    model.load()
                    onChanged()
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.error != null -> ErrorMessage(state.error!!, onRetry = model::load)
                    state.entries == null || sorted == null -> Loading()
                    entries.isEmpty() -> Message(Icons.Rounded.FolderOpen, "Deze map is leeg", "Er staat hier nog niets.")
                    view.grid -> FolderGrid(entries, state.selected, events)
                    else -> FolderList(entries, state.selected, events)
                }
            }
        }
    }

    if (newFolder) {
        NewFolderDialog(onDismiss = { newFolder = false }) { name ->
            newFolder = false
            model.createFolder(name, onChanged)
        }
    }
    details?.let { entry ->
        val location = generateSequence(entry.path.parent) { it.parent }.toList().reversed()
            .joinToString(" / ") { it.displayName(account) }
        DetailsDialog(entry, location) { details = null }
    }
}
