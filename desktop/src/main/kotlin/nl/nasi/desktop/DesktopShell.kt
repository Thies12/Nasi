package nl.nasi.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.savedstate.read
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.browse.LocalScrollTop
import nl.nasi.app.ui.common.BackHandler
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalRackCount
import nl.nasi.app.ui.common.WIDE_HEIGHT
import nl.nasi.app.ui.panel.SidePanel
import nl.nasi.app.ui.panel.TreeViewModel
import nl.nasi.app.ui.shell.BottomBar
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.shell.Tab
import nl.nasi.app.ui.shell.barPaint
import nl.nasi.app.ui.shell.tabOf
import nl.nasi.app.ui.theme.lineColor
import nl.nasi.app.ui.theme.tintFor
import nl.nasi.desktop.music.MiniCard
import nl.nasi.desktop.music.NowPlaying

private val PANEL_WIDTH = 300.dp

/**
 * Als de telefoon-app: breed een vast paneel links, smal een uitschuifpaneel en de onderbalk.
 * [search] komt van Ctrl+F.
 */
@Composable
fun DesktopShell(container: DesktopContainer, search: Flow<Unit>) {
    val navigation = rememberNavController()
    val tree = viewModel { TreeViewModel(container, createSavedStateHandle()) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val entry by navigation.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val folder = entry?.arguments?.read { if (contains("uri")) getString("uri") else null }
        ?.takeIf { route == Routes.FOLDER }?.let(NasPath::parse)
    var tab by rememberSaveable { mutableStateOf(Tab.MUSIC) }
    val scrollTop = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val racks = remember { mutableIntStateOf(0) }
    val music by container.music.state.collectAsStateWithLifecycle()
    // De speler is een laag boven de app, net als op de telefoon.
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    // Alleen als de wachtrij leeg raakt; vlak na "afspelen" loopt deze stand nog even achter.
    LaunchedEffect(music.current == null) { if (music.current == null) playerOpen = false }
    // Gaat er een ander scherm open (een video bijvoorbeeld), dan de speler weg.
    var seenEntry by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(entry?.id) {
        val id = entry?.id ?: return@LaunchedEffect
        if (seenEntry != null && seenEntry != id) playerOpen = false
        seenEntry = id
    }
    // De balken houden de kleur van wat er speelt of het laatst speelde.
    val remembered by container.uiPrefs.barTint.collectAsStateWithLifecycle()
    val playingTint = music.current?.let { tintFor(it.path.parent ?: it.path) }
    LaunchedEffect(playingTint) { playingTint?.let(container.uiPrefs::rememberBarTint) }
    val barTint = playingTint ?: remembered
    val switchTo: (String) -> Unit = { target ->
        navigation.navigate(target) {
            popUpTo(Tab.MUSIC.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    LaunchedEffect(route) { tabOf(route)?.let { tab = it } }
    val selectTab: (Tab) -> Unit = { chosen ->
        when {
            chosen != tab -> {
                tab = chosen
                switchTo(chosen.route)
                val shown = tabOf(navigation.currentDestination?.route)
                if (shown != null && shown != chosen) navigation.popBackStack(chosen.route, false)
            }
            route == chosen.route -> scrollTop.tryEmit(Unit)
            !navigation.popBackStack(chosen.route, false) -> switchTo(chosen.route)
        }
    }
    LaunchedEffect(search) {
        search.collect { navigation.navigate(Routes.SEARCH_ALL) { launchSingleTop = true } }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val permanent = maxWidth >= 840.dp
        val fullscreen = Routes.isFullscreen(route)
        val sideNav = permanent && maxHeight >= WIDE_HEIGHT
        val actions = DesktopActions(
            container,
            navigation,
            openMenu = if (permanent) null else ({ scope.launch { drawer.open() } }),
            openSearch = { navigation.navigate(Routes.SEARCH_ALL) { launchSingleTop = true } },
            selectTab = { kind -> selectTab(Tab.entries.first { it.kind == kind }) },
            showPlayer = { playerOpen = true },
            notify = { text -> scope.launch { snackbar.showSnackbar(text) } },
            notifyUndo = { text, undo ->
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(text, "Ongedaan maken", duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) undo()
                }
            },
        )
        // Eerst het scherm terug, dan pas het uitschuifpaneel; dat laatst aangemeld wint.
        BackHandler(enabled = navigation.previousBackStackEntry != null) { navigation.popBackStack() }
        BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
        val goTo: (String) -> Unit = { target ->
            scope.launch { drawer.close() }
            val chosen = Tab.entries.firstOrNull { it.route == target }
            if (chosen != null) selectTab(chosen)
            else navigation.navigate(target) {
                popUpTo(Tab.MUSIC.route) { saveState = false }
                launchSingleTop = true
            }
        }
        CompositionLocalProvider(
            LocalActions provides actions,
            LocalScrollTop provides scrollTop,
            LocalRackCount provides racks,
        ) {
            ModalNavigationDrawer(
                drawerState = drawer,
                gesturesEnabled = drawer.isOpen,
                drawerContent = {
                    if (!permanent) {
                        ModalDrawerSheet(drawer, Modifier.width(PANEL_WIDTH)) {
                            SidePanel(route, folder, tree, onNavigate = goTo)
                        }
                    }
                },
            ) {
                Row(Modifier.fillMaxSize()) {
                    if (permanent && !fullscreen) {
                        Box(Modifier.width(PANEL_WIDTH).fillMaxHeight()) {
                            SidePanel(route, folder, tree, if (sideNav) tab else null, barTint.takeIf { sideNav }, goTo)
                        }
                        VerticalDivider(thickness = 1.dp, color = lineColor())
                    }
                    Column(Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background)) {
                        Box(Modifier.weight(1f)) {
                            DesktopNav(navigation, tree, Modifier.fillMaxSize())
                            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                        }
                        val paint = barPaint(barTint)
                        if (!fullscreen && music.current != null) {
                            MiniCard(container.music, paint.tint) { playerOpen = true }
                        }
                        if (!fullscreen && !sideNav) BottomBar(tab, paint, selectTab)
                    }
                }
            }
            AnimatedVisibility(
                playerOpen && music.current != null,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
            ) {
                // Terug sluit de speler en raakt het scherm eronder niet.
                BackHandler { playerOpen = false }
                Box(Modifier.fillMaxSize().pointerInput(Unit) {}) { NowPlaying(container.music) { playerOpen = false } }
            }
            OpeningDialog(container, actions)
        }
    }
}

@Composable
private fun OpeningDialog(container: DesktopContainer, actions: DesktopActions) {
    val opener = container.opener
    val opening by opener.opening.collectAsStateWithLifecycle()
    when (val now = opening) {
        is Opening.Busy -> AlertDialog(
            onDismissRequest = opener::dismiss,
            title = { Text("Openen…") },
            text = {
                Column {
                    Text(now.entry.name)
                    LinearProgressIndicator(progress = { now.percent / 100f })
                }
            },
            confirmButton = { TextButton(onClick = opener::dismiss) { Text("Annuleren") } },
        )
        is Opening.Failed -> AlertDialog(
            onDismissRequest = opener::dismiss,
            title = { Text("Openen lukte niet") },
            text = { Text(now.message) },
            confirmButton = { TextButton(onClick = { opener.open(now.entry) }) { Text("Opnieuw proberen") } },
            dismissButton = { TextButton(onClick = opener::dismiss) { Text("Sluiten") } },
        )
        is Opening.OnlyDownload -> AlertDialog(
            onDismissRequest = opener::dismiss,
            title = { Text("Niet openen") },
            text = { Text("${now.entry.name}\n\nDit soort bestand start Nasi niet. Je kunt het wel downloaden.") },
            confirmButton = {
                TextButton(onClick = { opener.dismiss(); actions.download(listOf(now.entry)) }) { Text("Downloaden") }
            },
            dismissButton = { TextButton(onClick = opener::dismiss) { Text("Sluiten") } },
        )
        null -> Unit
    }
}
