package nl.nasi.app.ui.backup

import nl.nasi.app.ui.theme.thinBorder
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.nasi.app.data.backup.BackupAlbum
import nl.nasi.app.data.backup.BackupSettings
import nl.nasi.app.data.backup.GalleryAccess
import nl.nasi.app.data.backup.PhoneAlbum
import nl.nasi.app.data.backup.PhoneItem
import nl.nasi.app.data.backup.albumsOf
import nl.nasi.app.ui.common.LocalContainer

/** De albums van de telefoon, leeg zonder toegang. */
@Composable
internal fun albumChoices(access: GalleryAccess): List<PhoneAlbum> {
    val gallery = LocalContainer.current.backup.gallery
    val albums by produceState(emptyList<PhoneAlbum>(), access) {
        value = if (access == GalleryAccess.NONE) emptyList()
        else withContext(Dispatchers.IO) { albumsOf(gallery.read().items) }
    }
    return albums
}

/** Albums aan- en uitzetten; zonder keuze telt alleen de camera. */
internal fun LazyListScope.albumRows(
    albums: List<PhoneAlbum>,
    settings: BackupSettings,
    locked: Boolean,
    onChange: (List<BackupAlbum>) -> Unit,
) {
    if (albums.isEmpty()) return
    val chosen = settings.albums ?: albums.filter { it.isCamera }.map { BackupAlbum(it.id, it.name) }
    item {
        Text("Albums", Modifier.padding(start = 16.dp, top = 16.dp), style = MaterialTheme.typography.headlineSmall)
    }
    items(albums, key = { it.id }) { album ->
        val on = chosen.any { it.id == album.id }
        ListItem(
            headlineContent = { Text(album.name) },
            supportingContent = { Text(if (album.count == 1) "1 bestand" else "${album.count} bestanden") },
            leadingContent = { Cover(album.cover) },
            trailingContent = { Checkbox(checked = on, onCheckedChange = null, enabled = !locked) },
            modifier = Modifier.toggleable(on, enabled = !locked, role = Role.Checkbox) { wanted ->
                val others = chosen.filter { it.id != album.id }
                onChange(if (wanted) others + BackupAlbum(album.id, album.name) else others)
            },
        )
    }
}

@Composable
private fun Cover(item: PhoneItem) {
    val context = LocalContext.current
    val picture by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, item) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(item.uri, Size(192, 192), null).asImageBitmap() }
                .getOrNull()
        }
    }
    Box(
        Modifier.size(64.dp).clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(thinBorder(), MaterialTheme.shapes.medium),
    ) {
        picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}
