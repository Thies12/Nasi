package nl.nasi.app.ui.panel

import androidx.compose.animation.animateColorAsState
import nl.nasi.app.ui.shell.barSpec
import androidx.compose.foundation.shape.CircleShape
import nl.nasi.app.ui.shell.Tab
import nl.nasi.app.ui.shell.tabOf
import nl.nasi.app.ui.theme.Tint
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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Folder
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
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.shell.Routes

/**
 * Het paneel links: menu en mappenboom. [tab] is gegeven als het paneel de onderbalk vervangt;
 * [playing] is dan de kleur van wat er speelt, voor het gekozen onderdeel.
 */
@Composable
fun SidePanel(route: String?, folder: NasPath?, tree: TreeViewModel, tab: Tab? = null, playing: Tint? = null, onNavigate: (String) -> Unit) {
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
            item { HomeEntry(Tab.MUSIC, Icons.Rounded.LibraryMusic, route, tab, playing, onNavigate) }
            item { HomeEntry(Tab.FILM, Icons.Rounded.Movie, route, tab, playing, onNavigate) }
            item { HomeEntry(Tab.FILES, Icons.Rounded.Folder, route, tab, playing, onNavigate) }
            item {
                val tint = Tab.FILES.tint.takeIf { tab != null }
                Entry("Foto's per maand", Icons.Rounded.PhotoLibrary, route == Routes.PHOTOS, tint = tint) {
                    onNavigate(Routes.photos())
                }
            }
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
        val backupRoutes = listOf(Routes.BACKUP, Routes.BACKUP_REVIEW, Routes.BACKUP_TRASH)
        Entry("Fotoback-up", Icons.Rounded.Backup, route in backupRoutes, tint = Tab.FILES.tint.takeIf { tab != null }) { onNavigate(Routes.BACKUP) }
        Entry("Overdracht", Icons.Rounded.SwapVert, route == Routes.TRANSFERS, active, Tab.MUSIC.tint.takeIf { tab != null }) { onNavigate(Routes.TRANSFERS) }
        Entry("Instellingen", Icons.Rounded.Settings, route == Routes.SETTINGS, tint = Tab.FILM.tint.takeIf { tab != null }) { onNavigate(Routes.SETTINGS) }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun HomeEntry(entry: Tab, icon: ImageVector, route: String?, tab: Tab?, playing: Tint?, onNavigate: (String) -> Unit) {
    // Vervangt het paneel de onderbalk, dan blijft het onderdeel ook gekozen op de schermen eronder.
    val selected = if (tab == null) route == entry.route else tabOf(route) == entry && route != Routes.PHOTOS
    var tint = entry.tint.takeIf { tab != null }
    if (tint != null) {
        // Dezelfde pil als in de onderbalk.
        val base by animateColorAsState(playing?.second ?: tint.base, barSpec(), label = "pil")
        val on by animateColorAsState(playing?.onSecond ?: tint.on, barSpec(), label = "op pil")
        tint = Tint(base, on, tint.second, tint.onSecond)
    }
    Entry(entry.kind.label, icon, selected, tint = tint) { onNavigate(entry.route) }
}

@Composable
private fun Title(user: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_nasi), null, Modifier.padding(6.dp).size(44.dp), tint = Color.Unspecified)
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
private fun Entry(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    count: Int = 0,
    tint: Tint? = null,
    onClick: () -> Unit,
) {
    NavigationDrawerItem(
        label = { Text(label) },
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, null) },
        badge = if (count > 0) ({ Badge(containerColor = MaterialTheme.colorScheme.primary) { Text("$count") } }) else null,
        shape = if (tint == null) MaterialTheme.shapes.medium else CircleShape,
        modifier = Modifier.padding(horizontal = 8.dp),
        colors = if (tint == null) {
            NavigationDrawerItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
            )
        } else {
            NavigationDrawerItemDefaults.colors(
                selectedContainerColor = tint.base,
                selectedIconColor = tint.on,
                selectedTextColor = tint.on,
                selectedBadgeColor = tint.on,
            )
        },
    )
}
