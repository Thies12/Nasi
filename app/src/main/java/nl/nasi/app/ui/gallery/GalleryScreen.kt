package nl.nasi.app.ui.gallery

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.library.galleryTimeline
import nl.nasi.app.ui.browse.ListLayout
import nl.nasi.app.ui.browse.Section
import nl.nasi.app.ui.browse.SectionedList
import nl.nasi.app.ui.browse.photoSections
import nl.nasi.app.ui.common.ErrorMessage
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.home.Fetching
import nl.nasi.app.ui.home.ScanError
import nl.nasi.app.ui.shell.HomeTopBar
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.theme.gridPaper
import nl.nasi.app.ui.update.UpdateBanner

private val ALBUM_GRID = ListLayout(tile = 150.dp)

/** Wat de twee weergaven laten zien; in één keer uitgerekend, buiten de main thread. */
private class GalleryContent(val months: List<Section>, val albums: List<Section>)

/** Het tabblad Foto's: een tijdlijn of albums van jezelf of van samen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen() {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    val error by container.mediaIndex.error.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val shared by container.showShared.collectAsStateWithLifecycle()
    val current = account ?: return
    val share = (current.sharedRoot?.takeIf { shared } ?: current.personalRoot).share
    val personal = share == current.personalShare
    val content = computed("gallery-$share", library) {
        val origin = if (personal) Origin.PHOTOS_PERSONAL else Origin.PHOTOS_SHARED
        val photos = galleryTimeline(library.catalog, share, personal)
        GalleryContent(photoSections(photos, origin), albumSections(photos, current))
    }
    var albums by rememberSaveable { mutableStateOf(false) }
    // Elke weergave houdt zijn eigen plek.
    val monthState = rememberLazyListState()
    val albumState = rememberLazyListState()
    val header: @Composable () -> Unit = { GalleryHeader(personal, albums) { albums = it } }

    Column(Modifier.fillMaxSize().gridPaper()) {
        HomeTopBar(speakers = false)
        PullToRefreshBox(
            isRefreshing = false,
            onRefresh = { container.mediaIndex.refresh() },
            modifier = Modifier.weight(1f),
        ) {
            when {
                content == null -> Loading()
                content.months.isEmpty() -> NoPhotos(header, scanning != null, error)
                else -> SectionedList(
                    if (albums) content.albums else content.months,
                    if (albums) ALBUM_GRID else PHOTO_GRID,
                    state = if (albums) albumState else monthState,
                    top = listOf({ UpdateBanner() }, { if (error != null) ScanError(error!!) }, header),
                    cell = if (albums) null else { item, modifier -> PhotoCell(item, modifier) },
                )
            }
        }
    }
}

/** Geen foto's: nog aan het zoeken, mislukt, of echt leeg. */
@Composable
private fun NoPhotos(header: @Composable () -> Unit, scanning: Boolean, error: String?) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    Column(Modifier.fillMaxSize()) {
        UpdateBanner()
        header()
        when {
            scanning -> Fetching()
            error != null -> ErrorMessage(error, Modifier.weight(1f)) { container.mediaIndex.refresh() }
            else -> Message(
                Icons.Rounded.PhotoLibrary,
                "Nog geen foto's",
                "Met de fotoback-up komen de foto's van je telefoon hier te staan.",
                Modifier.weight(1f),
                button = "Fotoback-up",
                onButton = { actions.openPage(Routes.BACKUP) },
            )
        }
    }
}
