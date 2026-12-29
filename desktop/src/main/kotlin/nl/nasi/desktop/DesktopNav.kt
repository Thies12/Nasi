package nl.nasi.desktop

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import androidx.savedstate.read
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.desktop.video.DesktopVideoScreen
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.data.library.FileGroup
import nl.nasi.app.ui.files.FileGroupScreen
import nl.nasi.app.ui.files.FilesScreen
import nl.nasi.app.ui.film.FilmScreen
import nl.nasi.app.ui.folder.FolderScreen
import nl.nasi.app.ui.gallery.GalleryScreen
import nl.nasi.app.ui.gallery.PhotoFolderScreen
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.HomeScreen
import nl.nasi.app.ui.library.AlbumScreen
import nl.nasi.app.ui.library.ArtistScreen
import nl.nasi.app.ui.library.MusicScreen
import nl.nasi.app.ui.library.SeriesScreen
import nl.nasi.app.ui.open.CarouselScreen
import nl.nasi.app.ui.panel.TreeViewModel
import nl.nasi.app.ui.search.SearchScreen
import nl.nasi.app.ui.settings.AccountScreen
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.transfers.TransfersScreen
import nl.nasi.app.ui.viewer.PhotoViewerScreen

@Composable
fun DesktopNav(navigation: NavHostController, tree: TreeViewModel, modifier: Modifier = Modifier) {
    val container = LocalContainer.current as DesktopContainer
    NavHost(
        navController = navigation,
        startDestination = Routes.home(HomeKind.MUSIC),
        modifier = modifier,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() },
    ) {
        HomeKind.entries.forEach { kind ->
            composable(Routes.home(kind)) {
                when (kind) {
                    HomeKind.MUSIC -> HomeScreen()
                    HomeKind.FILM -> FilmScreen()
                    HomeKind.PHOTOS -> GalleryScreen()
                    HomeKind.FILES -> FilesScreen()
                }
            }
        }
        composable(Routes.CAROUSEL, listOf(optional("start"))) { entry ->
            val start = entry.text("start")?.let(NasPath::parse)
            val kind = HomeKind.valueOf(entry.text("kind") ?: HomeKind.FILM.name)
            CarouselScreen(entry.path(), kind, start)
        }
        composable(Routes.PHOTO_FOLDER) { PhotoFolderScreen(it.path()) }
        composable(Routes.MUSIC, listOf(optional("chip"))) { MusicScreen(it.text("chip")?.toIntOrNull() ?: 0) }
        composable(Routes.SEARCH, listOf(optional("within"))) { SearchScreen(it.text("within")?.let(NasPath::parse)) }
        composable(Routes.FILE_GROUP) { FileGroupScreen(FileGroup.valueOf(it.text("group") ?: FileGroup.OTHER.name)) }
        composable(Routes.ARTIST) { ArtistScreen(it.text("key").orEmpty()) }
        composable(Routes.ALBUM) { AlbumScreen(it.text("key").orEmpty()) }
        composable(Routes.SERIES) { SeriesScreen(it.text("key").orEmpty()) }
        composable(Routes.TRANSFERS) { TransfersScreen() }
        composable(Routes.SETTINGS) { DesktopSettings() }
        composable(Routes.ACCOUNT) { AccountScreen() }
        composable(Routes.VIDEO) {
            DesktopVideoScreen(container, it.path()) { next ->
                container.progressStore.addRecent(next)
                // De volgende neemt de plek van deze in, zodat terug naar de serie gaat.
                navigation.popBackStack()
                navigation.navigate(Routes.video(next.path))
            }
        }
        composable(Routes.FOLDER) {
            val folder = it.path()
            FolderScreen(folder) { tree.refresh(folder) }
        }
        composable(Routes.VIEWER) {
            PhotoViewerScreen(it.path(), Origin.valueOf(it.text("origin") ?: Origin.FOLDER.name))
        }
    }
}

private fun optional(name: String) = navArgument(name) {
    nullable = true
    defaultValue = null
}

// Op de computer zijn de argumenten geen Android-Bundle.
private fun NavBackStackEntry.text(name: String): String? =
    arguments?.read { if (contains(name) && !isNull(name)) getString(name) else null }

private fun NavBackStackEntry.path(): NasPath = NasPath.parse(text("uri").orEmpty())
