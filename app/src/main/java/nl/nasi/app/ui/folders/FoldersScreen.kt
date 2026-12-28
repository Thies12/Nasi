package nl.nasi.app.ui.folders

import nl.nasi.app.ui.common.computed
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.browse.LocalScrollTop
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.panel.FolderRow
import nl.nasi.app.ui.panel.StatusRow
import nl.nasi.app.ui.panel.TreeRow
import nl.nasi.app.ui.panel.TreeViewModel
import nl.nasi.app.ui.panel.treeRows

/** De verkenner als eigen tabblad: altijd live van de NAS. */
@Composable
fun FoldersScreen(tree: TreeViewModel) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val account by container.account.collectAsStateWithLifecycle()
    val state by tree.state.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val scrollTop = LocalScrollTop.current
    LaunchedEffect(scrollTop) { scrollTop.collect { list.animateScrollToItem(0) } }
    val roots = account?.roots.orEmpty()
    val rows = computed("tree-tab", roots, state) { treeRows(roots, state) }.orEmpty()
    Scaffold(topBar = { NasiTopBar("Mappen", back = true) }) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), state = list) {
            items(rows, key = { it.key }) { row ->
                when (row) {
                    is TreeRow.Folder -> FolderRow(
                        row = row,
                        name = row.path.displayName(account),
                        isCurrent = false,
                        isShared = row.path == account?.sharedRoot,
                        onToggle = { tree.toggle(row.path) },
                        onOpen = { actions.openFolder(row.path) },
                    )
                    is TreeRow.Failed -> StatusRow(row) { tree.load(row.parent) }
                    else -> StatusRow(row) {}
                }
            }
        }
    }
}
