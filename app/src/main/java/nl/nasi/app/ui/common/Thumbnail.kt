package nl.nasi.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import nl.nasi.app.data.media.QuickThumb
import nl.nasi.app.data.media.Thumb
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry

val FileKind.icon: ImageVector
    get() = when (this) {
        FileKind.FOLDER -> Icons.Rounded.Folder
        FileKind.IMAGE -> Icons.Rounded.Image
        FileKind.VIDEO -> Icons.Rounded.Movie
        FileKind.AUDIO -> Icons.Rounded.MusicNote
        FileKind.DOCUMENT -> Icons.Rounded.Description
        FileKind.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }

/** Verkleind plaatje van een bestand, met een pictogram zolang (of als) er niets is. */
@Composable
fun Thumbnail(entry: NasEntry, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
        val folder = entry.kind == FileKind.FOLDER
        Icon(
            entry.kind.icon,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(0.4f),
            tint = if (folder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Eerst het snelle voorproefje; de scherpe komt er bovenop.
        if (entry.kind == FileKind.IMAGE) {
            AsyncImage(QuickThumb(entry), contentDescription = null, Modifier.fillMaxSize(), contentScale = contentScale)
        }
        if (entry.kind.isMedia) {
            AsyncImage(Thumb(entry), contentDescription = null, Modifier.fillMaxSize(), contentScale = contentScale)
        }
    }
}
