package nl.nasi.app.ui.backup

import nl.nasi.app.ui.common.isWide
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.backup.BackupRecord
import nl.nasi.app.data.backup.BackupStatus
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Message
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.shell.Routes

/** Foto's die van de telefoon verwijderd zijn: houden of naar de prullenbak. */
@Composable
fun ReviewScreen() {
    val backup = LocalContainer.current.backup
    val actions = LocalActions.current
    val data by backup.data.collectAsStateWithLifecycle()
    val busy by backup.busy.collectAsStateWithLifecycle()
    val failures by backup.failures.collectAsStateWithLifecycle()
    val asked = data.withStatus(BackupStatus.ASK).sortedByDescending { it.taken }
    // Blijft bewaard bij draaien.
    var keptKeys by rememberSaveable { mutableStateOf(listOf<String>()) }
    var previewKey by rememberSaveable { mutableStateOf<String?>(null) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val (kept, remove) = asked.partition { it.nasPath.toUriString() in keptKeys }
    val snackbar = remember { SnackbarHostState() }
    BackupNotice(snackbar)
    LaunchedEffect(Unit) { backup.recheck() }

    fun open(record: BackupRecord) {
        if (record.entry().kind == FileKind.VIDEO) actions.openPage(Routes.video(record.nasPath))
        else previewKey = record.nasPath.toUriString()
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = isWide(maxWidth, maxHeight)
        Scaffold(
            topBar = { NasiTopBar("Mogen deze weg?", back = true) },
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (!wide && asked.isNotEmpty()) {
                    ReviewButtons(remove.size, kept.size, !busy, { backup.keep(asked) }) { confirming = true }
                }
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (asked.isEmpty()) {
                    Message(Icons.Rounded.CloudDone, "Niets te bekijken", "Er zijn geen foto's waar je iets over moet zeggen.")
                    return@Column
                }
                Row(Modifier.fillMaxSize()) {
                    PhotoGrid(asked.size, wide, Modifier.weight(1f).fillMaxHeight()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text("Deze staan niet meer op je telefoon. Tik op wat je wilt houden, houd vast om groot te zien.")
                        }
                        items(asked, key = { it.nasPath.toUriString() }) { record ->
                            val key = record.nasPath.toUriString()
                            PhotoTile(
                                record = record,
                                chosen = key in keptKeys,
                                chosenLabel = "Houden",
                                onClick = { keptKeys = if (key in keptKeys) keptKeys - key else keptKeys + key },
                                onLongClick = { open(record) },
                                error = failures[record.nasPath],
                            )
                        }
                    }
                    if (wide) ReviewColumn(remove.size, kept.size, !busy, { backup.keep(asked) }) { confirming = true }
                }
            }
        }
    }

    asked.firstOrNull { it.nasPath.toUriString() == previewKey }?.let { PhotoPreview(it.entry()) { previewKey = null } }
    if (confirming) {
        ConfirmTrash(remove.size, { confirming = false }) {
            confirming = false
            backup.moveToTrash(remove, kept)
        }
    }
}

@Composable
private fun ConfirmTrash(count: Int, onCancel: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("${photos(count)} naar de prullenbak?") },
        text = { Text("Je kunt ze nog 30 dagen terughalen. Daarna zijn ze echt weg van de NAS.") },
        confirmButton = { TextButton(onConfirm) { Text("Naar de prullenbak") } },
        dismissButton = { TextButton(onCancel) { Text("Annuleren") } },
    )
}
