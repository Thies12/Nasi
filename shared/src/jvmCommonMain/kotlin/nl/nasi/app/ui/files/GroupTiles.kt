package nl.nasi.app.ui.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.library.FileGroup
import nl.nasi.app.ui.theme.thinBorder
import java.util.Locale

private val FileGroup.icon: ImageVector
    get() = when (this) {
        FileGroup.BOOKS -> Icons.AutoMirrored.Rounded.MenuBook
        FileGroup.DOCUMENTS -> Icons.Rounded.Description
        FileGroup.PDF -> Icons.Rounded.PictureAsPdf
        FileGroup.SLIDES -> Icons.Rounded.Slideshow
        FileGroup.SHEETS -> Icons.Rounded.TableChart
        FileGroup.OTHER -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }

/** "3.440" */
internal fun grouped(count: Int): String = String.format(Locale.forLanguageTag("nl-NL"), "%,d", count)

/** Eén regel tegels; [columns] bepaalt de breedte, ook als de regel niet vol is. */
@Composable
internal fun TileRow(row: List<Pair<FileGroup, Int>>, columns: Int, onOpen: (FileGroup) -> Unit) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        row.forEach { (group, count) -> GroupTile(group, count, Modifier.weight(1f)) { onOpen(group) } }
        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
private fun GroupTile(group: FileGroup, count: Int, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = thinBorder(),
    ) {
        Column(Modifier.fillMaxWidth().heightIn(min = 104.dp).padding(14.dp)) {
            Icon(group.icon, null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Text(group.label, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
            Text(grouped(count), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
