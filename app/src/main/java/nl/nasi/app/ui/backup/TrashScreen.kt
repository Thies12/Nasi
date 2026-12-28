package nl.nasi.app.ui.backup

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import nl.nasi.app.ui.common.isWide
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.backup.BackupStatus
import nl.nasi.app.data.backup.daysLeft
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.shell.Routes

/** Wat in de prullenbak zit, en terugzetten. */
@Composable
fun TrashScreen() {
    val backup = LocalContainer.current.backup
    val actions = LocalActions.current
    val data by backup.data.collectAsStateWithLifecycle()
    val busy by backup.busy.collectAsStateWithLifecycle()
    val failures by backup.failures.collectAsStateWithLifecycle()
    val trashed = data.withStatus(BackupStatus.TRASHED).sortedByDescending { it.trashedAt }
    var chosenKeys by rememberSaveable { mutableStateOf(listOf<String>()) }
    var previewKey by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = trashed.filter { it.nasPath.toUriString() in chosenKeys }
    val snackbar = remember { SnackbarHostState() }
    BackupNotice(snackbar)

    val restore = @Composable { modifier: Modifier ->
        Button(
            onClick = {
                backup.restore(chosen)
                chosenKeys = emptyList()
            },
            modifier = modifier.padding(16.dp).heightIn(min = 52.dp),
            enabled = !busy && chosen.isNotEmpty(),
        ) { Text(if (chosen.isEmpty()) "Terugzetten" else "${chosen.size} terugzetten") }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = isWide(maxWidth, maxHeight)
        Scaffold(
            topBar = { NasiTopBar("Prullenbak", back = true) },
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = { if (!wide && chosen.isNotEmpty()) restore(Modifier.fillMaxWidth()) },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (trashed.isEmpty()) {
                    Message(Icons.Rounded.DeleteOutline, "De prullenbak is leeg", "Foto's blijven hier 30 dagen staan.")
                    return@Column
                }
                Row(Modifier.fillMaxSize()) {
                    PhotoGrid(trashed.size, wide, Modifier.weight(1f).fillMaxHeight()) {
                        items(trashed, key = { it.nasPath.toUriString() }) { record ->
                            val key = record.nasPath.toUriString()
                            val days = daysLeft(record)
                            PhotoTile(
                                record = record,
                                chosen = key in chosenKeys,
                                chosenLabel = "Terugzetten",
                                onClick = { chosenKeys = if (key in chosenKeys) chosenKeys - key else chosenKeys + key },
                                onLongClick = {
                                    if (record.entry().kind == FileKind.VIDEO) actions.openPage(Routes.video(record.nasPath))
                                    else previewKey = key
                                },
                                label = if (days == 1) "nog 1 dag" else "nog $days dagen",
                                error = failures[record.nasPath],
                            )
                        }
                    }
                    if (wide) restore(Modifier.width(240.dp).align(Alignment.Top))
                }
            }
        }
    }

    trashed.firstOrNull { it.nasPath.toUriString() == previewKey }?.let { PhotoPreview(it.entry()) { previewKey = null } }
}
