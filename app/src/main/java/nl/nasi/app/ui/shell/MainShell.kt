package nl.nasi.app.ui.shell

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
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val permanent = maxWidth >= 840.dp || (tablet && maxWidth > maxHeight)
        val fullscreen = Routes.isFullscreen(route)
        val actions = ShellActions(
            container,
            navigation,
            shell,
            openMenu = if (permanent) null else ({ scope.launch { drawer.open() } }),
        ) { text -> scope.launch { snackbar.showSnackbar(text) } }
        val goTo: (String) -> Unit = { target ->
            scope.launch { drawer.close() }
            navigation.navigate(target) {
                popUpTo(Routes.START) { inclusive = target == Routes.START }
                launchSingleTop = true
            }
        }
        CompositionLocalProvider(LocalActions provides actions) {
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
                        val mini = !fullscreen && music.current != null
                        var area = Modifier.weight(1f)
                        if (panelShown) area = area.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                        if (!fullscreen) area = area.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        if (mini) area = area.consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                        Box(area) {
                            NavGraph(navigation, tree::refresh, Modifier.fillMaxSize())
                            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                        }
                        if (mini) MiniPlayer { navigation.navigate(Routes.PLAYER) { launchSingleTop = true } }
                    }
                }
            }
            OpeningDialog(shell) { snackbar.showSnackbar("Geen app gevonden die dit bestand kan openen.") }
        }
    }
}
