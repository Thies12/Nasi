package nl.nasi.app.ui.settings

import nl.nasi.app.LocalApp
import nl.nasi.app.ui.common.formatSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import nl.nasi.app.ui.theme.thinBorder
import nl.nasi.app.ui.common.isWide
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Surface
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.BuildConfig
import nl.nasi.app.data.update.UpdateState
import nl.nasi.app.ui.backup.BackupSettingsRow
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.common.formatDate
import nl.nasi.app.ui.lock.LockRows
import nl.nasi.app.ui.theme.ThemeMode
import nl.nasi.app.ui.update.UpdateBanner

@Composable
fun SettingsScreen() {
    Scaffold(topBar = { NasiTopBar("Instellingen", back = true) }) { padding ->
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            val wide = isWide(maxWidth, maxHeight)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                UpdateBanner()
                if (wide) Columns() else OneColumn()
            }
        }
    }
}

@Composable
private fun OneColumn() {
    BackupSettingsRow()
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    ThemeRows()
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    AccountRows()
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    LockRows()
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    StorageRows()
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    UpdateRows()
    HorizontalDivider(Modifier.padding(vertical = 8.dp))
    AboutRows()
}

/** Op een breed scherm twee kolommen met elke groep in een eigen vlak. */
@Composable
private fun Columns() {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Group { BackupSettingsRow() }
            Group { ThemeRows() }
            Group { AccountRows() }
            Group { LockRows() }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Group { StorageRows() }
            Group { UpdateRows() }
            Group { AboutRows() }
        }
    }
}

@Composable
private fun Group(content: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = thinBorder(),
    ) {
        Column(Modifier.padding(vertical = 8.dp)) { content() }
    }
}

@Composable
private fun AboutRows() {
    PairedTvRow()
    SignOutRow()
    Row(Icons.Rounded.Info, "Versie", BuildConfig.VERSION_NAME)
}

@Composable
private fun Row(
    icon: ImageVector,
    title: String,
    text: String?,
    isError: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = text?.let {
            { Text(it, color = if (isError) MaterialTheme.colorScheme.error else Color.Unspecified) }
        },
        leadingContent = { Icon(icon, null) },
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
    )
}

/** Licht, donker of zoals de telefoon. */
@Composable
private fun ThemeRows() {
    val prefs = LocalApp.current.uiPrefs
    val chosen by prefs.themeMode.collectAsStateWithLifecycle()
    Text("Uiterlijk", Modifier.padding(start = 16.dp, top = 12.dp), style = MaterialTheme.typography.titleLarge)
    Column(Modifier.selectableGroup()) {
        ThemeMode.entries.forEach { mode ->
            ListItem(
                headlineContent = { Text(mode.label) },
                leadingContent = { RadioButton(selected = mode == chosen, onClick = null) },
                modifier = Modifier.selectable(mode == chosen, role = Role.RadioButton) { prefs.setThemeMode(mode) },
            )
        }
    }
}

@Composable
private fun AccountRows() {
    val account by LocalApp.current.account.collectAsStateWithLifecycle()
    val current = account ?: return
    val address = if (current.port == 445) current.host else "${current.host}:${current.port}"
    val actions = LocalActions.current
    Row(Icons.Rounded.ManageAccounts, current.user, "$address · adres of wachtwoord wijzigen", onClick = actions::showAccount)
}

@Composable
private fun StorageRows() {
    val container = LocalApp.current
    val index by container.mediaIndex.index.collectAsStateWithLifecycle()
    val scanning by container.mediaIndex.progress.collectAsStateWithLifecycle()
    val error by container.mediaIndex.error.collectAsStateWithLifecycle()
    var cleared by remember { mutableStateOf(false) }
    // De grootte van beide caches; op schijf kijken hoort niet op de main thread.
    val size by produceState("", cleared) {
        // Wissen loopt op de achtergrond.
        if (cleared) delay(1_000)
        value = withContext(Dispatchers.IO) { " · " + formatSize(container.images.size()) }
    }
    val skipped = index?.takeIf { it.truncated && !it.partial }
        ?.let { " · Niet alles gelezen: te diepe mappen zijn overgeslagen" }.orEmpty()
    val status = when {
        scanning != null -> "Bezig: ${scanning!!.items} gevonden in ${scanning!!.folders} mappen"
        error != null -> error!!
        index != null -> "${index!!.items.size} bestanden · ${formatDate(index!!.scannedAt)}$skipped"
        else -> "Nog niet gezocht"
    }
    Row(Icons.Rounded.Refresh, "Opnieuw zoeken naar bestanden", status, onClick = { container.mediaIndex.refresh(full = true) })
    val readTags by container.uiPrefs.readTags.collectAsStateWithLifecycle()
    ListItem(
        headlineContent = { Text("Muziekinfo uit bestanden lezen") },
        supportingContent = { Text("Betere titels en albums. Rustig op de achtergrond, niet op mobiel internet.") },
        leadingContent = { Icon(Icons.Rounded.LibraryMusic, null) },
        trailingContent = { Switch(checked = readTags, onCheckedChange = null) },
        modifier = Modifier.toggleable(readTags, role = Role.Switch, onValueChange = container.uiPrefs::setReadTags),
    )
    Row(
        Icons.Rounded.CleaningServices,
        "Tijdelijke bestanden wissen",
        if (cleared) "Gewist$size" else "Miniaturen en geopende bestanden$size",
    ) {
        container.clearCacheNow()
        cleared = true
    }
}

@Composable
private fun UpdateRows() {
    val updates = LocalApp.current.updates
    val automatic by updates.automatic.collectAsStateWithLifecycle()
    val state by updates.state.collectAsStateWithLifecycle()
    val status = when (val now = state) {
        UpdateState.Checking -> "Zoeken…"
        UpdateState.UpToDate -> "Je hebt de nieuwste versie"
        is UpdateState.Failed -> now.message
        is UpdateState.Idle -> null
        else -> "Er staat een nieuwe versie klaar"
    }
    Row(Icons.Rounded.SystemUpdate, "Zoeken naar updates", status, isError = state is UpdateState.Failed) { updates.check() }
    ListItem(
        headlineContent = { Text("Automatisch zoeken naar updates") },
        leadingContent = { Icon(Icons.Rounded.Update, null) },
        trailingContent = { Switch(checked = automatic, onCheckedChange = null) },
        modifier = Modifier.toggleable(automatic, role = Role.Switch, onValueChange = updates::setAutomatic),
    )
}

/** Alleen als er een Nasi TV gekoppeld is. */
@Composable
private fun PairedTvRow() {
    val container = LocalApp.current
    val count by container.tvPairings.count.collectAsStateWithLifecycle()
    if (count == 0) return
    Row(
        Icons.Rounded.Tv,
        "Gekoppelde tv's vergeten",
        "$count gekoppeld; daarna is de code op de tv weer nodig",
        onClick = container.cast::forgetPairedTvs,
    )
}

@Composable
private fun SignOutRow() {
    val container = LocalApp.current
    var asking by rememberSaveable { mutableStateOf(false) }
    Row(Icons.AutoMirrored.Rounded.Logout, "Uitloggen", "Wist je gegevens van dit apparaat") { asking = true }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("Uitloggen?") },
        text = { Text("Lopende uploads en downloads stoppen. Je bestanden op de NAS blijven gewoon staan.") },
        confirmButton = {
            TextButton(onClick = {
                asking = false
                container.signOutNow()
            }) { Text("Uitloggen") }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text("Blijven") } },
    )
}
