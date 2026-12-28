package nl.nasi.app.ui.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.backup.BackupProgress
import nl.nasi.app.data.backup.BackupSettings
import nl.nasi.app.data.backup.GalleryAccess
import nl.nasi.app.data.backup.ManualBackup
import nl.nasi.app.data.backup.backupPermissions
import nl.nasi.app.data.backup.galleryAccess
import nl.nasi.app.ui.common.LocalContainer

/** Aanzetten legt eerst uit wat er gebeurt en vraagt dan de rechten. */
@Composable
internal fun EnableSwitch(enabled: Boolean, locked: Boolean, onAccessChanged: () -> Unit) {
    val backup = LocalContainer.current.backup
    val context = LocalContext.current
    var explaining by rememberSaveable { mutableStateOf(false) }
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val allowed = galleryAccess(context) != GalleryAccess.NONE
        refused = !allowed
        if (allowed) backup.setEnabled(true)
        onAccessChanged()
    }
    val on = enabled && !locked
    ListItem(
        headlineContent = { Text("Foto's en video's back-uppen", style = MaterialTheme.typography.titleLarge) },
        supportingContent = { Text("Een keer per dag, alleen via wifi, naar je eigen map") },
        trailingContent = { Switch(checked = on, onCheckedChange = null, enabled = !locked) },
        modifier = Modifier.toggleable(on, enabled = !locked, role = Role.Switch) { wanted ->
            if (wanted) explaining = true else backup.setEnabled(false)
        },
    )
    if (refused && !on) NoAccessPanel()
    if (!explaining) return
    AlertDialog(
        onDismissRequest = { explaining = false },
        title = { Text("Fotoback-up aanzetten") },
        text = {
            Text(
                "Elke avond zet Nasi nieuwe foto's en video's in jouw map op de NAS, alleen via wifi. " +
                    "Verwijder je een foto van je telefoon, dan blijft hij op de NAS staan tot jij zegt dat hij " +
                    "weg mag.\n\nNasi vraagt zo om toegang tot al je foto's en video's.",
            )
        },
        confirmButton = {
            TextButton(onClick = {
                explaining = false
                ask.launch(backupPermissions())
            }) { Text("Doorgaan") }
        },
        dismissButton = { TextButton(onClick = { explaining = false }) { Text("Niet nu") } },
    )
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    runCatching { context.startActivity(intent) }
}

@Composable
internal fun PartialPanel() {
    val context = LocalContext.current
    Panel(quietTint) {
        Text("Nasi ziet maar een deel van je foto's", style = MaterialTheme.typography.titleLarge)
        Text("Alleen de gekozen foto's gaan mee, en verwijderde foto's worden niet herkend. Sta alles toe.")
        Button(onClick = { openAppSettings(context) }) { Text("Naar de instellingen") }
    }
}

@Composable
internal fun NoAccessPanel() {
    val context = LocalContext.current
    Panel(askTint) {
        Text("Nasi mag niet bij je foto's", style = MaterialTheme.typography.titleLarge)
        Text("Geef bij Rechten toegang tot foto's en video's.")
        Button(onClick = { openAppSettings(context) }) { Text("Naar de instellingen") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeRow(settings: BackupSettings, locked: Boolean) {
    val backup = LocalContainer.current.backup
    var choosing by rememberSaveable { mutableStateOf(false) }
    Panel(quietTint, onClick = if (locked) null else ({ choosing = true })) {
        Text("Tijd", style = MaterialTheme.typography.titleLarge)
        Text("Elke dag om %02d:%02d".format(settings.hour, settings.minute))
    }
    if (!choosing) return
    val state = rememberTimePickerState(settings.hour, settings.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = { choosing = false },
        title = { Text("Hoe laat?") },
        text = { TimePicker(state) },
        confirmButton = {
            TextButton(onClick = {
                choosing = false
                backup.setTime(state.hour, state.minute)
            }) { Text("Bewaren") }
        },
        dismissButton = { TextButton(onClick = { choosing = false }) { Text("Annuleren") } },
    )
}

/** Wat er op de knop staat en of hij in te drukken is. */
internal data class NowLabel(val text: String, val enabled: Boolean)

internal fun nowLabel(on: Boolean, locked: Boolean, progress: BackupProgress?, manual: ManualBackup): NowLabel = when {
    !on || locked -> NowLabel("Nu back-uppen", false)
    progress != null -> NowLabel("Bezig: ${progress.done + 1} van ${progress.total}", false)
    else -> when (manual) {
        ManualBackup.SEARCHING -> NowLabel("Foto's zoeken…", false)
        ManualBackup.STARTING -> NowLabel("Starten…", true)
        ManualBackup.WAITING_WIFI -> NowLabel("Wacht op wifi", true)
        ManualBackup.RETRY -> NowLabel("Opnieuw proberen", true)
        ManualBackup.IDLE -> NowLabel("Nu back-uppen", true)
    }
}

@Composable
internal fun NowButton(on: Boolean, locked: Boolean, progress: BackupProgress?) {
    val backup = LocalContainer.current.backup
    val manual by backup.manual.collectAsStateWithLifecycle()
    val label = nowLabel(on, locked, progress, manual)
    Button(
        onClick = backup::backupNow,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).heightIn(min = 56.dp),
        enabled = label.enabled,
    ) { Text(label.text, style = MaterialTheme.typography.titleLarge) }
}

/** Batterijbesparing kan de avondronde uitstellen. */
@Composable
internal fun BatteryRow() {
    val context = LocalContext.current
    fun free() = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    var unrestricted by remember { mutableStateOf(free()) }
    LifecycleResumeEffect(Unit) {
        unrestricted = free()
        onPauseOrDispose {}
    }
    val text = if (unrestricted) "Batterijbesparing staat uit voor Nasi."
    else "Door batterijbesparing kan de back-up later komen."
    ListItem(
        headlineContent = { Text(text) },
        trailingContent = {
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }) { Text("Instellen") }
        },
    )
}
