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
    val asked = data.asked()
    // Wat hier aangetikt is blijft in beeld zolang dit scherm open is; de keuze zelf is meteen bewaard.
    var tapped by rememberSaveable { mutableStateOf(listOf<String>()) }
    var previewKey by rememberSaveable { mutableStateOf<String?>(null) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    val kept = data.withStatus(BackupStatus.KEEP).filter { it.nasPath.toUriString() in tapped }
    val shown = (asked + kept).sortedWith(compareByDescending<BackupRecord> { it.taken }.thenBy { it.nasPath.path })
    val snackbar = remember { SnackbarHostState() }
    BackupNotice(snackbar)
    LaunchedEffect(Unit) { backup.recheck() }

    fun open(record: BackupRecord) {
        if (record.entry().kind == FileKind.VIDEO) actions.openPage(Routes.video(record.nasPath))
        else previewKey = record.nasPath.toUriString()
    }

    fun toggle(record: BackupRecord) {
        if (busy) return
        val key = record.nasPath.toUriString()
        if (key !in tapped) tapped = tapped + key
        if (record.status == BackupStatus.KEEP) backup.unkeep(record) else backup.keep(listOf(record))
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = isWide(maxWidth, maxHeight)
        Scaffold(
            topBar = { NasiTopBar("Mogen deze weg?", back = true) },
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (!wide && asked.isNotEmpty()) {
                    ReviewButtons(asked.size, kept.size, !busy, { backup.keep(asked) }) { confirming = true }
                }
            },
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (shown.isEmpty()) {
                    Message(Icons.Rounded.CloudDone, "Niets te bekijken", "Er zijn geen foto's waar je iets over moet zeggen.")
                    return@Column
                }
                Row(Modifier.fillMaxSize()) {
                    PhotoGrid(shown.size, wide, Modifier.weight(1f).fillMaxHeight()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text("Deze staan niet meer op je telefoon. Tik op wat je wilt houden, houd vast om groot te zien.")
                        }
                        items(shown, key = { it.nasPath.toUriString() }) { record ->
                            PhotoTile(
                                record = record,
                                chosen = record.status == BackupStatus.KEEP,
                                chosenLabel = "Houden",
                                onClick = { toggle(record) },
                                onLongClick = { open(record) },
                                error = failures[record.nasPath],
                            )
                        }
                    }
                    if (wide && asked.isNotEmpty()) {
                        ReviewColumn(asked.size, kept.size, !busy, { backup.keep(asked) }) { confirming = true }
                    }
                }
            }
        }
    }

    shown.firstOrNull { it.nasPath.toUriString() == previewKey }?.let { PhotoPreview(it.entry()) { previewKey = null } }
    if (confirming) {
        ConfirmTrash(asked.size, { confirming = false }) {
            confirming = false
            backup.moveToTrash(asked)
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
