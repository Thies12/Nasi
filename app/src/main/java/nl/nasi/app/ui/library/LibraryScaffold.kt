package nl.nasi.app.ui.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar

/** Het gemeenschappelijke deel van Video's, Foto's en Muziek: filter, verversen, leeg en fout. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScaffold(
    title: String,
    kind: FileKind,
    emptyIcon: ImageVector,
    content: @Composable (List<NasEntry>, ShareFilter) -> Unit,
) {
    val container = LocalContainer.current
    val index by container.mediaIndex.index.collectAsStateWithLifecycle()
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    val error by container.mediaIndex.error.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(ShareFilter.ALL) }
    val entries = filter.apply(index?.ofKind(kind).orEmpty(), account)

    Scaffold(topBar = { NasiTopBar(title) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (account?.sharedRoot != null) FilterChips(filter) { filter = it }
            if (scanning != null) LinearProgressIndicator(Modifier.fillMaxWidth())
            PullToRefreshBox(false, container.mediaIndex::refresh, Modifier.fillMaxSize()) {
                when {
                    entries.isNotEmpty() -> content(entries, filter)
                    scanning != null -> Loading()
                    error != null -> ErrorMessage(error!!, onRetry = container.mediaIndex::refresh)
                    else -> Message(emptyIcon, "Niets gevonden", "Trek omlaag om opnieuw te zoeken.")
                }
            }
        }
    }
}
