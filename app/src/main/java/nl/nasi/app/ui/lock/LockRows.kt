package nl.nasi.app.ui.lock

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import nl.nasi.app.LocalApp
import nl.nasi.app.ui.theme.isNasiDark

/** De instellingen van het slot. */
@Composable
fun LockRows() {
    var changing by rememberSaveable { mutableStateOf(false) }
    Text("Beveiliging", Modifier.padding(start = 16.dp, top = 12.dp), style = MaterialTheme.typography.titleLarge)
    ListItem(
        headlineContent = { Text("Pincode wijzigen") },
        supportingContent = { Text("Nodig als je Nasi een uur niet gebruikt hebt") },
        leadingContent = { Icon(Icons.Rounded.Lock, null) },
        modifier = Modifier.clickable { changing = true },
    )
    if (rememberFingerprintAvailable()) FingerprintRow()
    if (changing) ChangePinDialog { changing = false }
}

@Composable
private fun FingerprintRow() {
    val lock = LocalApp.current.lock
    ListItem(
        headlineContent = { Text("Openen met vingerafdruk of gezicht") },
        leadingContent = { Icon(Icons.Rounded.Fingerprint, null) },
        trailingContent = { Switch(checked = lock.fingerprint, onCheckedChange = null) },
        modifier = Modifier.toggleable(lock.fingerprint, role = Role.Switch) { lock.fingerprint = it },
    )
}

/** Eerst de huidige code, dan een nieuwe. */
@Composable
private fun ChangePinDialog(onClose: () -> Unit) {
    val lock = LocalApp.current.lock
    var checked by remember { mutableStateOf(false) }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        ReadableStatusBar()
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (checked) {
                PinChooser(firstTitle = "Kies een nieuwe pincode", onDone = onClose)
            } else {
                PinGate(
                    title = "Je huidige pincode",
                    text = "Typ eerst de code die je nu hebt.",
                    attempt = lock::check,
                    onOk = { checked = true },
                    footer = { TextButton(onClick = onClose) { Text("Annuleren") } },
                )
            }
        }
    }
}

/** Een venster volgt niet vanzelf licht of donker: de pictogrammen bovenin moeten leesbaar blijven. */
@Composable
private fun ReadableStatusBar() {
    val view = LocalView.current
    val light = !isNasiDark()
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = light
        bars.isAppearanceLightNavigationBars = light
    }
}
