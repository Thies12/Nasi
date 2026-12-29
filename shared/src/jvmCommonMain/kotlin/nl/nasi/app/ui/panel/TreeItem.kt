package nl.nasi.app.ui.panel

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val INDENT = 14.dp
private const val MAX_INDENT = 6

@Composable
fun FolderRow(
    row: TreeRow.Folder,
    name: String,
    isCurrent: Boolean,
    isShared: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    val color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val turn by animateFloatAsState(if (row.expanded) 90f else 0f, label = "pijl")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(if (isCurrent) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLowest)
            .padding(start = INDENT * minOf(row.depth, MAX_INDENT)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onToggle) {
            Icon(Icons.Rounded.ChevronRight, if (row.expanded) "$name dichtklappen" else "$name openklappen", Modifier.rotate(turn))
        }
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).clickable(onClick = onOpen).semantics { selected = isCurrent },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = when {
                row.depth > 0 -> Icons.Rounded.Folder
                isShared -> Icons.Rounded.FolderShared
                else -> Icons.Rounded.Home
            }
            Icon(icon, null, Modifier.size(20.dp), tint = color)
            Spacer(Modifier.width(10.dp))
            Text(name, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 8.dp))
        }
    }
}

/** Laden, mislukt of leeg, onder een opengeklapte map. */
@Composable
fun StatusRow(row: TreeRow, onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = INDENT * minOf(row.depth, MAX_INDENT) + 56.dp, end = 12.dp).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        when (row) {
            is TreeRow.Busy -> CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            is TreeRow.Empty -> Text("Geen mappen", color = muted, style = MaterialTheme.typography.bodySmall)
            is TreeRow.Failed -> {
                Text(row.message, Modifier.weight(1f), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetry) { Text("Opnieuw") }
            }
            is TreeRow.Folder -> Unit
        }
    }
}
