package nl.nasi.app.ui.panel

import androidx.compose.foundation.lazy.rememberLazyListState
import nl.nasi.app.ui.common.WithScrollbar
import org.jetbrains.compose.resources.painterResource
import nl.nasi.app.res.Res
import nl.nasi.app.res.ic_nasi
import androidx.compose.animation.animateColorAsState
import nl.nasi.app.ui.shell.barSpec
import nl.nasi.app.ui.shell.Tab
import nl.nasi.app.ui.shell.tabOf
import nl.nasi.app.ui.theme.TEXT_CONTRAST
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.readable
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.transfer.TransferState
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.displayName
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.shell.rootFor

private const val FAINT = 0.1f

/**
 * Het paneel links: menu en mappenboom. [tab] is gegeven als het paneel de onderbalk vervangt;
 * [playing] is dan de kleur van wat er speelt, voor het accent van het gekozen onderdeel.
 */
@Composable
fun SidePanel(route: String?, folder: NasPath?, tree: TreeViewModel, tab: Tab? = null, playing: Tint? = null, onNavigate: (String) -> Unit) {
    val container = LocalContainer.current
    val account by container.account.collectAsStateWithLifecycle()
    val state by tree.state.collectAsStateWithLifecycle()
    val transfers by container.transferManager.transfers.collectAsStateWithLifecycle(emptyList())
    val active = transfers.count { it.state == TransferState.WAITING || it.state == TransferState.RUNNING }
    val shared by container.showShared.collectAsStateWithLifecycle()
    // Alleen de gekozen share; staat de geopende map in de andere, dan die erbij.
    val roots = account?.let { own -> own.roots.filter { it == own.rootFor(shared) || it.share == folder?.share } }.orEmpty()
    LaunchedEffect(folder) { if (folder != null) tree.reveal(folder) }
    val rows = computed("tree-panel", roots, state) { treeRows(roots, state) }.orEmpty()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start)),
    ) {
        val listState = rememberLazyListState()
        WithScrollbar(listState, Modifier.weight(1f)) { place ->
            LazyColumn(place, state = listState) {
                item { Title(account?.user.orEmpty()) }
                item { HomeEntry(Tab.MUSIC, Icons.Rounded.LibraryMusic, route, tab, playing, onNavigate) }
                item { HomeEntry(Tab.FILM, Icons.Rounded.Movie, route, tab, playing, onNavigate) }
                item { HomeEntry(Tab.PHOTOS, Icons.Rounded.PhotoLibrary, route, tab, playing, onNavigate) }
                item { HomeEntry(Tab.FILES, Icons.Rounded.Folder, route, tab, playing, onNavigate) }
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
        }
        // Altijd in beeld, hoe lang de mappenboom ook is.
        HorizontalDivider()
        val backupRoutes = listOf(Routes.BACKUP, Routes.BACKUP_REVIEW, Routes.BACKUP_TRASH)
        if (container.hasBackup) Entry("Fotoback-up", Icons.Rounded.Backup, route in backupRoutes, accent = Tab.FILES.tint.base.takeIf { tab != null }) { onNavigate(Routes.BACKUP) }
        Entry("Overdracht", Icons.Rounded.SwapVert, route == Routes.TRANSFERS, active, Tab.MUSIC.tint.base.takeIf { tab != null }) { onNavigate(Routes.TRANSFERS) }
        Entry("Instellingen", Icons.Rounded.Settings, route == Routes.SETTINGS, accent = Tab.FILM.tint.base.takeIf { tab != null }) { onNavigate(Routes.SETTINGS) }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun HomeEntry(entry: Tab, icon: ImageVector, route: String?, tab: Tab?, playing: Tint?, onNavigate: (String) -> Unit) {
    // Vervangt het paneel de onderbalk, dan blijft het onderdeel ook gekozen op de schermen eronder.
    val selected = if (tab == null) route == entry.route else tabOf(route) == entry
    var accent: Color? = null
    if (tab != null) {
        // Dezelfde kleur als het lijntje in de onderbalk.
        val animated by animateColorAsState(playing?.second ?: entry.tint.base, barSpec(), label = "accent")
        accent = animated
    }
    Entry(entry.kind.label, icon, selected, accent = accent) { onNavigate(entry.route) }
}

@Composable
private fun Title(user: String) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(Res.drawable.ic_nasi), null, Modifier.padding(6.dp).size(44.dp), tint = Color.Unspecified)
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

/** Gekozen is rustig: een heel licht vlak met pictogram en tekst in de accentkleur. */
@Composable
private fun Entry(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    count: Int = 0,
    accent: Color? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val wanted = accent ?: colors.primary
    // Leesbaar op het paneel met het lichte vlak erover.
    val under = wanted.copy(alpha = FAINT).compositeOver(colors.surfaceContainerLowest)
    val shown = readable(wanted, under, colors.onSurface, TEXT_CONTRAST)
    NavigationDrawerItem(
        label = { Text(label, fontWeight = if (selected) FontWeight.Bold else null) },
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, null) },
        badge = if (count > 0) ({ Badge(containerColor = colors.primary) { Text("$count") } }) else null,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.padding(horizontal = 8.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = wanted.copy(alpha = FAINT),
            selectedIconColor = shown,
            selectedTextColor = shown,
        ),
    )
}
