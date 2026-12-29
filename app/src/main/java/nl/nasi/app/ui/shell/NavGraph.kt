package nl.nasi.app.ui.shell

import nl.nasi.app.ui.search.SearchScreen
import nl.nasi.app.ui.panel.TreeViewModel
import nl.nasi.app.ui.library.SeriesScreen
import nl.nasi.app.ui.library.ArtistScreen
import nl.nasi.app.ui.library.AlbumScreen
import nl.nasi.app.ui.folders.FoldersScreen
import androidx.navigation.navArgument
import androidx.navigation.NavBackStackEntry
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.backup.BackupScreen
import nl.nasi.app.ui.backup.ReviewScreen
import nl.nasi.app.ui.backup.TrashScreen
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.folder.FolderScreen
import nl.nasi.app.ui.library.MusicScreen
import nl.nasi.app.ui.library.VideosScreen
import nl.nasi.app.ui.settings.AccountScreen
import nl.nasi.app.ui.settings.SettingsScreen
import nl.nasi.app.ui.document.DocumentScreen
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.HomeScreen
import nl.nasi.app.ui.gallery.GalleryScreen
import nl.nasi.app.ui.gallery.PhotoFolderScreen
import nl.nasi.app.ui.open.CarouselScreen
import nl.nasi.app.ui.transfers.TransfersScreen
import nl.nasi.app.ui.video.VideoScreen
import nl.nasi.app.ui.viewer.PhotoViewerScreen

@Composable
fun NavGraph(navigation: NavHostController, tree: TreeViewModel, modifier: Modifier = Modifier) {
    NavHost(
        navController = navigation,
        startDestination = Routes.home(HomeKind.MUSIC),
        modifier = modifier,
        enterTransition = { fadeIn() + scaleIn(initialScale = 0.98f) },
        exitTransition = { fadeOut() },
        popEnterTransition = { fadeIn() },
        popExitTransition = { fadeOut() },
    ) {
        HomeKind.entries.forEach { kind ->
            composable(Routes.home(kind)) { if (kind == HomeKind.PHOTOS) GalleryScreen() else HomeScreen(kind) }
        }
        composable(
            Routes.CAROUSEL,
            listOf(optional("start"), optional("home")),
            enterTransition = { fadeIn() + scaleIn(initialScale = 0.9f) },
        ) { entry ->
            val start = entry.arguments?.getString("start")?.let(NasPath::parse)
            CarouselScreen(entry.path(), entry.kind(), start, entry.arguments?.getString("home") == "true")
        }
        composable(Routes.DOCUMENT) { DocumentScreen(it.path()) }
        composable(Routes.VIDEOS, listOf(optional("chip"))) { VideosScreen(it.chip()) }
        composable(Routes.PHOTO_FOLDER) { PhotoFolderScreen(it.path()) }
        composable(Routes.MUSIC, listOf(optional("chip"))) { MusicScreen(it.chip()) }
        composable(Routes.SEARCH, listOf(optional("within"))) { entry ->
            SearchScreen(entry.arguments?.getString("within")?.let(NasPath::parse))
        }
        composable(Routes.FOLDERS) { FoldersScreen(tree) }
        composable(Routes.ARTIST) { ArtistScreen(it.arguments?.getString("key").orEmpty()) }
        composable(Routes.ALBUM) { AlbumScreen(it.arguments?.getString("key").orEmpty()) }
        composable(Routes.SERIES) { SeriesScreen(it.arguments?.getString("key").orEmpty()) }
        composable(Routes.TRANSFERS) { TransfersScreen() }
        composable(Routes.SETTINGS) { SettingsScreen() }
        composable(Routes.ACCOUNT) { AccountScreen() }
        composable(Routes.BACKUP) { BackupScreen() }
        composable(Routes.BACKUP_REVIEW) { ReviewScreen() }
        composable(Routes.BACKUP_TRASH) { TrashScreen() }
        composable(Routes.FOLDER) { entry ->
            val folder = NasPath.parse(entry.arguments?.getString("uri").orEmpty())
            FolderScreen(folder) { tree.refresh(folder) }
        }
        composable(Routes.VIEWER) { entry ->
            val path = NasPath.parse(entry.arguments?.getString("uri").orEmpty())
            val origin = Origin.valueOf(entry.arguments?.getString("origin") ?: Origin.FOLDER.name)
            PhotoViewerScreen(path, origin)
        }
        composable(Routes.VIDEO) { entry ->
            VideoScreen(NasPath.parse(entry.arguments?.getString("uri").orEmpty()))
        }
    }
}

private fun optional(name: String) = navArgument(name) {
    nullable = true
    defaultValue = null
}

private fun NavBackStackEntry.path(): NasPath = NasPath.parse(arguments?.getString("uri").orEmpty())

private fun NavBackStackEntry.kind(): HomeKind = HomeKind.valueOf(arguments?.getString("kind") ?: HomeKind.FILES.name)

private fun NavBackStackEntry.chip(): Int = arguments?.getString("chip")?.toIntOrNull() ?: 0
