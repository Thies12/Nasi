package nl.nasi.app.ui.start

import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.browse.LocalScrollTop
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.height
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.index.ScanProgress
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.update.UpdateBanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartScreen() {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val index by container.mediaIndex.index.collectAsStateWithLifecycle()
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    val error by container.mediaIndex.error.collectAsStateWithLifecycle()
    val progress by container.progressStore.state.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val partial = index?.partial == true
    val content = computed("start", library.catalog, progress, account, partial) {
        container.startRows.apply(startContent(library.catalog, progress, account), partial)
    }

    Scaffold(topBar = { NasiTopBar("Start", cast = true) }) { padding ->
        PullToRefreshBox(
            isRefreshing = false,
            onRefresh = { container.mediaIndex.refresh() },
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            if (content == null) {
                Loading()
                return@PullToRefreshBox
            }
            val anything = content.hero != null || content.quick.isNotEmpty() || content.shelves.isNotEmpty()
            when {
                // Ook tijdens de eerste scan meteen bruikbaar: de mappen werken altijd.
                anything || scanning != null -> Shelves(content, scanning, error)
                error != null -> ErrorMessage(error!!, onRetry = { container.mediaIndex.refresh() })
                else -> Column { UpdateBanner(); Empty() }
            }
        }
    }
}

@Composable
private fun Shelves(content: StartContent, scanning: ScanProgress?, error: String?) {
    val actions = LocalActions.current
    val container = LocalContainer.current
    val account by container.account.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val scrollTop = LocalScrollTop.current
    LaunchedEffect(scrollTop) { scrollTop.collect { list.animateScrollToItem(0) } }
    LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(bottom = 24.dp)) {
        item { UpdateBanner() }
        if (scanning != null) item { ScanLine(scanning) }
        if (error != null) item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(error, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { container.mediaIndex.refresh() }) { Text("Opnieuw proberen") }
            }
        }
        if (content.quick.isNotEmpty()) item { QuickTiles(content.quick) }
        content.hero?.let { hero -> item { HeroBanner(hero) { actions.open(hero.entry) } } }
        // Zolang er nog niets gevonden is, kun je meteen de mappen in.
        if (content.hero == null && content.shelves.isEmpty()) item {
            Column(Modifier.padding(16.dp)) {
                account?.roots.orEmpty().forEach { root ->
                    OutlinedButton(onClick = { actions.openFolder(root) }, Modifier.fillMaxWidth()) {
                        Text(root.displayName(account))
                    }
                }
            }
        }
        items(content.shelves, key = { it.title }) { ShelfRow(it) }
    }
}

/** Een dunne, stille regel; nooit iets waar je op moet wachten. */
@Composable
private fun ScanLine(progress: ScanProgress) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)) {
        Text(
            "Nasi zoekt nog: ${progress.items} gevonden",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 2.dp).height(2.dp))
    }
}

@Composable
private fun Empty() {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val account by container.account.collectAsStateWithLifecycle()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val target = account?.personalRoot ?: return@rememberLauncherForActivityResult
        if (uris.isNotEmpty()) {
            container.transferManager.enqueueUploads(uris, target)
            actions.showTransfers()
        }
    }
    Message(
        Icons.Rounded.CloudUpload,
        "Nog niets te zien",
        "Zet foto's, video's of muziek op de NAS. Trek omlaag om opnieuw te zoeken.",
        button = "Uploaden naar Mijn map",
        onButton = { pick.launch(arrayOf("*/*")) },
    )
}
