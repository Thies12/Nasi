package nl.nasi.app.ui.gallery

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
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
import nl.nasi.app.data.nas.FileKind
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

/** Wat de weergaven laten zien; in één keer uitgerekend, buiten de main thread. */
private class GalleryContent(val months: List<Section>, val albums: List<Section>, val videos: List<Section>)

/** Het tabblad Foto's: foto's en eigen video's als tijdlijn, albums of alleen video's, van jezelf of van samen. */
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
        val photos = galleryTimeline(library.catalog, share)
        val videos = photos.filter { it.entry.kind == FileKind.VIDEO }
        GalleryContent(photoSections(photos, origin), albumSections(photos, current), photoSections(videos, origin))
    }
    var view by rememberSaveable { mutableStateOf(GalleryView.TIMELINE) }
    // Elke weergave houdt zijn eigen plek.
    val states = GalleryView.entries.map { rememberLazyListState() }
    val header: @Composable () -> Unit = { GalleryHeader(personal, view) { view = it } }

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
                else -> GalleryList(content, view, states[view.ordinal], error, header)
            }
        }
    }
}

@Composable
private fun GalleryList(
    content: GalleryContent,
    view: GalleryView,
    state: LazyListState,
    error: String?,
    header: @Composable () -> Unit,
) {
    val sections = when (view) {
        GalleryView.TIMELINE -> content.months
        GalleryView.ALBUMS -> content.albums
        GalleryView.VIDEOS -> content.videos
    }
    val albums = view == GalleryView.ALBUMS
    val none: @Composable () -> Unit = {
        if (sections.isEmpty()) Text("Nog geen eigen video's.", Modifier.padding(16.dp))
    }
    SectionedList(
        sections,
        if (albums) ALBUM_GRID else PHOTO_GRID,
        state = state,
        top = listOf({ UpdateBanner() }, { if (error != null) ScanError(error) }, header, none),
        cell = if (albums) null else { item, modifier -> PhotoCell(item, modifier) },
    )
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
                if (container.hasBackup) "Met de fotoback-up komen de foto's van je telefoon hier te staan."
                else "Foto's en eigen video's op de NAS komen hier te staan.",
                Modifier.weight(1f),
                button = if (container.hasBackup) "Fotoback-up" else null,
                onButton = { actions.openPage(Routes.BACKUP) },
            )
        }
    }
}
