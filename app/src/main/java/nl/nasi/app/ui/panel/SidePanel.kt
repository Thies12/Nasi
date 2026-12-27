package nl.nasi.app.ui.panel

import nl.nasi.app.ui.common.computed
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.R
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.transfer.TransferState
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.shell.Routes

/** Het paneel links: menu en mappenboom. */
@Composable
fun SidePanel(route: String?, folder: NasPath?, tree: TreeViewModel, onNavigate: (String) -> Unit) {
    val container = LocalContainer.current
    val account by container.account.collectAsStateWithLifecycle()
    val state by tree.state.collectAsStateWithLifecycle()
    val transfers by container.transferManager.transfers.collectAsStateWithLifecycle(emptyList())
    val active = transfers.count { it.state == TransferState.WAITING || it.state == TransferState.RUNNING }
    val roots = account?.roots.orEmpty()
    LaunchedEffect(folder) { if (folder != null) tree.reveal(folder) }
    val rows = computed("tree-panel", roots, state) { treeRows(roots, state) }.orEmpty()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)),
    ) {
        LazyColumn(Modifier.weight(1f)) {
            item { Title(account?.user.orEmpty()) }
            item { Entry("Start", Icons.Rounded.Home, route == Routes.START) { onNavigate(Routes.START) } }
            item {
                Entry("Zoeken", Icons.Rounded.Search, route == Routes.SEARCH) { onNavigate(Routes.SEARCH_ALL) }
            }
            item { Entry("Bibliotheek", Icons.Rounded.CollectionsBookmark, route == Routes.LIBRARY) { onNavigate(Routes.LIBRARY) } }
            item { Entry("Video's", Icons.Rounded.Movie, route == Routes.VIDEOS) { onNavigate(Routes.videos()) } }
            item { Entry("Foto's", Icons.Rounded.PhotoLibrary, route == Routes.PHOTOS) { onNavigate(Routes.photos()) } }
            item { Entry("Muziek", Icons.Rounded.LibraryMusic, route == Routes.MUSIC) { onNavigate(Routes.music()) } }
            item { Heading("Mappen") }
            items(rows, key = { it.key }) { row ->
                when (row) {
                    is TreeRow.Folder -> FolderRow(
                        row = row,
                        name = row.path.displayName(account),
                        isCurrent = row.path == folder,
                        isShared = row.path == account?.sharedRoot,
                        onToggle = { tree.toggle(row.path) },
                        onOpen = { onNavigate(Routes.folder(row.path)) },
                    )
                    is TreeRow.Failed -> StatusRow(row) { tree.load(row.parent) }
                    else -> StatusRow(row) {}
                }
            }
        }
        // Altijd in beeld, hoe lang de mappenboom ook is.
        HorizontalDivider()
        Entry("Overdracht", Icons.Rounded.SwapVert, route == Routes.TRANSFERS, active) { onNavigate(Routes.TRANSFERS) }
        Entry("Instellingen", Icons.Rounded.Settings, route == Routes.SETTINGS) { onNavigate(Routes.SETTINGS) }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun Title(user: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(56.dp), tint = Color.Unspecified)
        Spacer(Modifier.width(8.dp))
        Column {
            Text("Nasi", style = MaterialTheme.typography.titleLarge)
            Text(user, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        Modifier.padding(start = 24.dp, top = 20.dp, bottom = 6.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun Entry(label: String, icon: ImageVector, selected: Boolean, count: Int = 0, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label) },
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, null) },
        badge = if (count > 0) ({ Badge(containerColor = MaterialTheme.colorScheme.primary) { Text("$count") } }) else null,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.padding(horizontal = 8.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.primary,
        ),
    )
}
