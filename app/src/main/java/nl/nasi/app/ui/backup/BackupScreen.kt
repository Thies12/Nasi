package nl.nasi.app.ui.backup

import nl.nasi.app.ui.common.isWide
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.backup.BackupStatus
import nl.nasi.app.data.backup.GalleryAccess
import nl.nasi.app.data.backup.galleryAccess
import nl.nasi.app.data.nas.isReadOnly
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.theme.gridPaper

@Composable
fun BackupScreen() {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val context = LocalContext.current
    val data by container.backup.data.collectAsStateWithLifecycle()
    val progress by container.backup.progress.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    val locked = account?.isReadOnly() == true
    var access by remember { mutableStateOf(galleryAccess(context)) }
    // De rechten kunnen in de instellingen van Android veranderd zijn.
    LifecycleResumeEffect(Unit) {
        access = galleryAccess(context)
        onPauseOrDispose {}
    }
    val albums = albumChoices(access)
    val snackbar = remember { SnackbarHostState() }
    BackupNotice(snackbar)
    val asking = data.asked().size
    val trashed = data.withStatus(BackupStatus.TRASHED).size

    val status: LazyListScope.() -> Unit = {
        if (locked) item { LockedPanel() }
        data.warning?.let { item { WarningPanel(it) } }
        item { StatusPanel(data, progress, locked) }
        item { EnableSwitch(data.settings.enabled, locked) { access = galleryAccess(context) } }
        if (access == GalleryAccess.PARTIAL) item { PartialPanel() }
        if (access == GalleryAccess.NONE && data.settings.enabled) item { NoAccessPanel() }
    }
    val review: LazyListScope.() -> Unit = {
        if (asking > 0) item {
            Panel(askTint, onClick = { actions.openPage(Routes.BACKUP_REVIEW) }) {
                Text("${photos(asking)} om te bekijken", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
    val time: LazyListScope.() -> Unit = { item { TimeRow(data.settings, locked) } }
    val now: LazyListScope.() -> Unit = { item { NowButton(data.settings.enabled, locked, progress) } }
    val battery: LazyListScope.() -> Unit = { item { BatteryRow() } }
    val trash: LazyListScope.() -> Unit = {
        item {
            Panel(quietTint, onClick = { actions.openPage(Routes.BACKUP_TRASH) }) {
                Text("Prullenbak", style = MaterialTheme.typography.titleLarge)
                Text(if (trashed == 0) "Leeg" else photos(trashed))
            }
        }
    }
    val chooser: LazyListScope.() -> Unit = { albumRows(albums, data.settings, locked, container.backup::setAlbums) }

    Scaffold(
        topBar = { NasiTopBar("Fotoback-up", back = true) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize().gridPaper()) {
            if (isWide(maxWidth, maxHeight)) {
                Row(Modifier.fillMaxSize()) {
                    Rows(Modifier.weight(1f).fillMaxHeight()) { status(); now(); review() }
                    Rows(Modifier.weight(1f).fillMaxHeight()) { time(); trash(); chooser(); battery() }
                }
            } else {
                Rows(Modifier.fillMaxSize()) { status(); review(); time(); now(); battery(); trash(); chooser() }
            }
        }
    }
}

@Composable
private fun Rows(modifier: Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(modifier, contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp), content = content)
}

/** Korte berichten van de back-up onderin het scherm. */
@Composable
internal fun BackupNotice(snackbar: SnackbarHostState) {
    val backup = LocalContainer.current.backup
    val notice by backup.notice.collectAsStateWithLifecycle()
    LaunchedEffect(notice) {
        notice?.let {
            // Eerst tonen: noticeShown() verandert de sleutel en zou de snackbar meteen afbreken.
            snackbar.showSnackbar(it)
            backup.noticeShown()
        }
    }
}
