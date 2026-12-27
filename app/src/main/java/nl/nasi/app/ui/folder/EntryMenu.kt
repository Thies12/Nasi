package nl.nasi.app.ui.folder

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import nl.nasi.app.data.nas.NasEntry

/** Menu per bestand. Er is bewust geen verwijderen of hernoemen. */
@Composable
fun EntryMenu(
    entry: NasEntry,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onDetails: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { open = true }) {
            if (tint == Color.Unspecified) {
                Icon(Icons.Rounded.MoreVert, "Meer voor ${entry.name}")
            } else {
                Icon(Icons.Rounded.MoreVert, "Meer voor ${entry.name}", tint = tint)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            fun choose(action: () -> Unit): () -> Unit = {
                open = false
                action()
            }
            DropdownMenuItem(text = { Text("Openen") }, onClick = choose(onOpen))
            if (!entry.isFolder) DropdownMenuItem(text = { Text("Downloaden") }, onClick = choose(onDownload))
            DropdownMenuItem(text = { Text("Details") }, onClick = choose(onDetails))
        }
    }
}
