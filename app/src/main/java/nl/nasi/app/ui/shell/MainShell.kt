package nl.nasi.app.ui.shell

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import nl.nasi.app.ui.theme.lineColor
import nl.nasi.app.ui.common.WIDE_HEIGHT
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.runtime.LaunchedEffect
import nl.nasi.app.ui.browse.LocalScrollTop
import kotlinx.coroutines.flow.MutableSharedFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import nl.nasi.app.ui.cast.castTint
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import nl.nasi.app.ui.common.LocalRackCount
import nl.nasi.app.ui.theme.tintFor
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

    // De speler is een laag boven de app, geen eigen scherm.
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    var playerTurn by rememberSaveable { mutableIntStateOf(0) }
    var covering by remember { mutableStateOf(false) }
    val showPlayer = {
        if (!playerOpen) playerTurn++
        playerOpen = true
    }
    val focus = LocalFocusManager.current
    LaunchedEffect(playerOpen) { if (playerOpen) focus.clearFocus() }
    // Gaat er iets anders open (een melding, een video op de tv), dan de speler weg.
    var seenEntry by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(entry?.id) {
        val id = entry?.id ?: return@LaunchedEffect
        if (seenEntry != null && seenEntry != id) playerOpen = false
        seenEntry = id
    }
    // Een plek voor de kleur van wat er speelt, voor alle balken; de laatste blijft bewaard.
    val remembered by container.uiPrefs.barTint.collectAsStateWithLifecycle()
    val playing = if (casting.connected) casting.current?.let { castTint(casting) }
    else music.current?.let { tintFor(it.path.parent ?: it.path) }
    LaunchedEffect(playing) { playing?.let(container.uiPrefs::rememberBarTint) }
    val barTint = playing ?: if (casting.connected) castTint(casting) else remembered

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val permanent = maxWidth >= 840.dp || (tablet && maxWidth > maxHeight)
        val fullscreen = Routes.isFullscreen(route)
        // Met het vaste paneel op een hoog scherm is de onderbalk dubbelop.
        val sideNav = permanent && maxHeight >= WIDE_HEIGHT
        // In de cd- of bandenbak blader je door te vegen; dan mag het paneel niet meekomen.
        // Niet bij de thuisvideo's: daar staan ook met Banden aan gewoon mappen.
        val racks = remember { mutableIntStateOf(0) }
        val rackShown = racks.intValue > 0
        var tab by rememberSaveable { mutableStateOf(Tab.MUSIC) }
        val scrollTop = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
        // Elk tabblad bewaart zijn eigen stapel schermen en plek.
        val switchTo: (String) -> Unit = { target ->
            navigation.navigate(target) {
                popUpTo(Tab.MUSIC.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
        // De balk volgt wat er in beeld is; zoeken, instellingen en losse mappen laten hem staan.
        LaunchedEffect(route) { tabOf(route)?.let { tab = it } }
        val selectTab: (Tab) -> Unit = { chosen ->
            when {
                chosen != tab -> {
                    tab = chosen
                    switchTo(chosen.route)
                    // Komt er toch een scherm van een ander tabblad terug, dan naar het begin van dit tabblad.
                    val shown = tabOf(navigation.currentDestination?.route)
                    if (shown != null && shown != chosen) navigation.popBackStack(chosen.route, false)
                }
                // Nog eens tikken: terug naar het begin van de tab, of naar boven.
                route == chosen.route -> scrollTop.tryEmit(Unit)
                !navigation.popBackStack(chosen.route, false) -> switchTo(chosen.route)
            }
        }
        val notifyUndo: (String, () -> Unit) -> Unit = { text, undo ->
            scope.launch {
                // Een oudere melding maakt plaats, anders komt deze pas veel later.
                snackbar.currentSnackbarData?.dismiss()
                val result = snackbar.showSnackbar(text, "Ongedaan maken", duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) undo()
            }
        }
        val actions = ShellActions(
            container,
            navigation,
            shell,
            openMenu = if (permanent) null else ({ scope.launch { drawer.open() } }),
            openSearch = { navigation.navigate(Routes.SEARCH_ALL) { launchSingleTop = true } },
            showPlayer = showPlayer,
            selectTab = { kind -> selectTab(Tab.entries.first { it.kind == kind }) },
            notify = { text -> scope.launch { snackbar.showSnackbar(text) } },
            notifyUndo = notifyUndo,
        )
        val goTo: (String) -> Unit = { target ->
            scope.launch { drawer.close() }
            val chosen = Tab.entries.firstOrNull { it.route == target }
            if (chosen != null) {
                selectTab(chosen)
            } else {
                navigation.navigate(target) {
                    popUpTo(Tab.MUSIC.route) { saveState = false }
                    launchSingleTop = true
                }
            }
        }
        // De speaker hield ermee op: dat moet te zien zijn, ook als de speler dicht is.
        LaunchedEffect(casting.notice) {
            val notice = casting.notice ?: return@LaunchedEffect
            container.cast.noticeShown()
            scope.launch { snackbar.showSnackbar(notice) }
        }
        // Vanuit de melding van de fotoback-up, ook als de app al open stond.
        val review by container.backup.reviewRequested.collectAsStateWithLifecycle()
        LaunchedEffect(review) {
            if (review) {
                drawer.close()
                playerOpen = false
                navigation.navigate(Routes.BACKUP_REVIEW) { launchSingleTop = true }
                container.backup.reviewShown()
            }
        }
        CompositionLocalProvider(
            LocalActions provides actions,
            LocalScrollTop provides scrollTop,
            LocalRackCount provides racks,
        ) {
            // Helemaal bedekt wordt de app niet getekend; met de speler open is hij niet te bedienen.
            Box(
                Modifier
                    .drawWithContent { if (!covering) drawContent() }
                    .then(if (playerOpen) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                ModalNavigationDrawer(
                    drawerState = drawer,
                    gesturesEnabled = !permanent && !playerOpen && (drawer.isOpen || (!fullscreen && !rackShown)),
                    drawerContent = {
                        if (!permanent) {
                            ModalDrawerSheet(drawer, Modifier.width(PANEL_WIDTH), windowInsets = WindowInsets()) {
                                SidePanel(route, folder, tree, onNavigate = goTo)
                            }
                        }
                    },
                ) {
                    Row(Modifier.fillMaxSize()) {
                        val panelShown = permanent && !fullscreen
                        if (panelShown) {
                            Box(Modifier.width(PANEL_WIDTH).fillMaxHeight()) {
                                val accent = barTint.takeIf { sideNav }
                                SidePanel(route, folder, tree, if (sideNav) tab else null, accent, goTo)
                            }
                            if (sideNav) VerticalDivider(thickness = 1.dp, color = lineColor())
                        }
                        Column(Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background)) {
                            var area = Modifier.weight(1f)
                            var card: Modifier = Modifier
                            if (panelShown) {
                                area = area.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                                card = card.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                            }
                            card = card.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                            val tabs = !fullscreen && !sideNav
                            if (!fullscreen) {
                                area = area.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                                // De onderkant regelt de voet.
                                area = area.consumeWindowInsets(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                            }
                            Box(area) {
                                NavGraph(navigation, tree, Modifier.fillMaxSize())
                                if (!playerOpen) SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
                            }
                            Footer(barTint, casting, music, fullscreen, tabs, playerOpen, tab, selectTab, showPlayer, card)
                        }
                    }
                }
            }
            PlayerLayer(playerOpen, playerTurn, { playerOpen = false }) { covering = it }
            if (playerOpen) SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
            OpeningDialog(shell) { snackbar.showSnackbar("Geen app gevonden die dit bestand kan openen.") }
        }
    }
}
