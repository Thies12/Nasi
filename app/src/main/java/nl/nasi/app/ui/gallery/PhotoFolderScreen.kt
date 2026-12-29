package nl.nasi.app.ui.gallery

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.library.galleryTimeline
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.browse.SectionedList
import nl.nasi.app.ui.browse.photoSections
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.common.displayName

/** Eén album: de foto's van een map als raster. */
@Composable
fun PhotoFolderScreen(folder: NasPath) {
    val container = LocalContainer.current
    val library by container.library.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val personal = folder.share == account?.personalShare
    val sections = computed("photo-folder-${folder.toUriString()}", library) {
        val photos = galleryTimeline(library.catalog, folder.share, personal)
        photoSections(photos.filter { it.entry.path.parent == folder }, Origin.PHOTO_FOLDER)
    }
    Column(Modifier.fillMaxSize()) {
        NasiTopBar(backupMonth(folder) ?: folder.displayName(account), back = true, cast = true, speakers = false)
        when {
            sections == null -> Loading()
            sections.isEmpty() -> Message(Icons.Rounded.PhotoLibrary, "Geen foto's", "In deze map staan geen foto's meer.")
            else -> SectionedList(sections, PHOTO_GRID) { item, modifier -> PhotoCell(item, modifier) }
        }
    }
}
