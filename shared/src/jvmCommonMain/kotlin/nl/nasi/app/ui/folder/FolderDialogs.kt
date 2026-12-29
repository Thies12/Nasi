package nl.nasi.app.ui.folder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.formatDate
import nl.nasi.app.ui.common.formatSize

@Composable
fun NewFolderDialog(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val valid = NasPath.isValidName(name.trim())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nieuwe map") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Naam") }, singleLine = true)
                if (name.isNotBlank() && !valid) {
                    Text("Deze naam kan niet.", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name) }, enabled = valid) { Text("Maken") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuleren") } },
    )
}

private val FileKind.label: String
    get() = when (this) {
        FileKind.FOLDER -> "Map"
        FileKind.IMAGE -> "Foto"
        FileKind.VIDEO -> "Video"
        FileKind.AUDIO -> "Muziek"
        FileKind.DOCUMENT -> "Document"
        FileKind.OTHER -> "Bestand"
    }

@Composable
fun DetailsDialog(entry: NasEntry, location: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Soort: ${entry.kind.label}")
                if (!entry.isFolder) Text("Grootte: ${formatSize(entry.size)}")
                Text("Gewijzigd: ${formatDate(entry.modified)}")
                Text("Plek: $location")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Sluiten") } },
    )
}
