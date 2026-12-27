package nl.nasi.app.ui.shell

import androidx.compose.runtime.LaunchedEffect
import nl.nasi.app.ui.browse.LocalScrollTop
import kotlinx.coroutines.flow.MutableSharedFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import nl.nasi.app.ui.cast.CastMini
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.music.MiniPlayer
import nl.nasi.app.ui.panel.SidePanel
import nl.nasi.app.ui.panel.TreeViewModel

private val PANEL_WIDTH = 300.dp

/** Paneel links, het scherm rechts en onderaan de minispeler. */
@Composable
fun MainShell() {
    val container = LocalContainer.current
    val navigation = rememberNavController()
    val tree = viewModel { TreeViewModel(container, createSavedStateHandle()) }
    val shell = viewModel { ShellViewModel(container) }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val entry by navigation.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val folder = entry?.arguments?.getString("uri")?.takeIf { route == Routes.FOLDER }?.let(NasPath::parse)
    val music by container.music.state.collectAsStateWithLifecycle()
    val casting by container.cast.state.collectAsStateWithLifecycle()
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val permanent = maxWidth >= 840.dp || (tablet && maxWidth > maxHeight)
        val fullscreen = Routes.isFullscreen(route)
        val bottomBar = !permanent && !tablet
        var tab by rememberSaveable { mutableStateOf(Tab.START) }
        val scrollTop = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
        // Elk tabblad bewaart zijn eigen stapel schermen en plek.
        val switchTo: (String) -> Unit = { target ->
            navigation.navigate(target) {
                popUpTo(Routes.START) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        // Terug tot op Start: dan staat de balk ook weer op Start.
        LaunchedEffect(route) { if (route == Routes.START) tab = Tab.START }
        val selectTab: (Tab) -> Unit = { chosen ->
            val atRoot = route == (if (chosen == Tab.SEARCH) Routes.SEARCH else chosen.route)
            when {
                chosen != tab -> {
                    tab = chosen
                    switchTo(chosen.route)
                }
                // Nog eens tikken: terug naar het begin van de tab, of naar boven.
                atRoot -> scrollTop.tryEmit(Unit)
                !navigation.popBackStack(if (chosen == Tab.SEARCH) Routes.SEARCH else chosen.route, false) -> {
                    switchTo(chosen.route)
                }
            }
        }
        val actions = ShellActions(
            container,
            navigation,
            shell,
            openMenu = if (permanent) null else ({ scope.launch { drawer.open() } }),
            openSearch = if (permanent || bottomBar) null else ({ switchTo(Routes.SEARCH_ALL) }),
        ) { text -> scope.launch { snackbar.showSnackbar(text) } }
        val goTo: (String) -> Unit = { target ->
            scope.launch { drawer.close() }
            val chosen = Tab.entries.firstOrNull { it.route == target }
            if (chosen != null) {
                selectTab(chosen)
            } else {
                navigation.navigate(target) {
                    popUpTo(Routes.START) { saveState = false }
                    launchSingleTop = true
                }
            }
        }
        CompositionLocalProvider(LocalActions provides actions, LocalScrollTop provides scrollTop) {
            ModalNavigationDrawer(
                drawerState = drawer,
                gesturesEnabled = !permanent && (!fullscreen || drawer.isOpen),
                drawerContent = {
                    if (!permanent) {
                        ModalDrawerSheet(drawer, Modifier.width(PANEL_WIDTH), windowInsets = WindowInsets()) {
                            SidePanel(route, folder, tree, goTo)
                        }
                    }
                },
            ) {
                Row(Modifier.fillMaxSize()) {
                    val panelShown = permanent && !fullscreen
                    if (panelShown) {
                        Box(Modifier.width(PANEL_WIDTH).fillMaxHeight()) { SidePanel(route, folder, tree, goTo) }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        val mini = !fullscreen && (music.current != null || casting.connected)
                        var area = Modifier.weight(1f)
                        if (panelShown) area = area.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                        if (!fullscreen) area = area.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        val tabs = bottomBar && !fullscreen
                        if (mini || tabs) area = area.consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        Box(area) {
                            NavGraph(navigation, tree, Modifier.fillMaxSize())
                            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                        }
                        val miniModifier = if (tabs) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier
                        if (mini && casting.connected) {
                            CastMini(casting)
                        } else if (mini) {
                            Box(miniModifier) {
                                MiniPlayer { navigation.navigate(Routes.PLAYER) { launchSingleTop = true } }
                            }
                        }
                        if (tabs) BottomBar(tab, selectTab)
                    }
                }
            }
            OpeningDialog(shell) { snackbar.showSnackbar("Geen app gevonden die dit bestand kan openen.") }
        }
    }
}
