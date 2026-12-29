package nl.nasi.app.ui.folder

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.settings.FolderView
import nl.nasi.app.data.settings.SortOrder

/** Sorteren, raster of lijst en (als het mag) een nieuwe map. */
@Composable
fun FolderToolbar(view: FolderView, canWrite: Boolean, onView: (FolderView) -> Unit, onNewFolder: () -> Unit) {
    var sorting by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            TextButton(onClick = { sorting = true }) {
                Icon(Icons.AutoMirrored.Rounded.Sort, null, Modifier.padding(end = 8.dp))
                Text(view.sort.label)
            }
            DropdownMenu(sorting, { sorting = false }) {
                SortOrder.entries.forEach { order ->
                    DropdownMenuItem(
                        text = { Text(order.label) },
                        leadingIcon = { RadioButton(order == view.sort, onClick = null) },
                        onClick = {
                            sorting = false
                            onView(view.copy(sort = order))
                        },
                    )
                }
            }
        }
        Box(Modifier.weight(1f))
        if (canWrite) {
            IconButton(onClick = onNewFolder) {
                Icon(Icons.Rounded.CreateNewFolder, "Nieuwe map", tint = MaterialTheme.colorScheme.primary)
            }
        }
        IconButton(onClick = { onView(view.copy(grid = !view.grid)) }) {
            if (view.grid) {
                Icon(Icons.AutoMirrored.Rounded.ViewList, "Als lijst tonen")
            } else {
                Icon(Icons.Rounded.GridView, "Als raster tonen")
            }
        }
    }
}
