package nl.nasi.desktop

import java.io.File
import nl.nasi.desktop.update.DesktopUpdateBanner
import nl.nasi.desktop.update.DesktopUpdate
import androidx.compose.material3.Checkbox
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.theme.ThemeMode

@Composable
fun DesktopSettings() {
    val container = LocalContainer.current as DesktopContainer
    val actions = LocalActions.current
    val account by container.account.collectAsStateWithLifecycle()
    val theme by container.uiPrefs.themeMode.collectAsStateWithLifecycle()
    var leaving by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    Scaffold(topBar = { NasiTopBar("Instellingen", back = true) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text("Weergave", Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
            ThemeMode.entries.forEach { mode ->
                ListItem(
                    headlineContent = { Text(if (mode == ThemeMode.SYSTEM) "Zoals Windows" else mode.label) },
                    leadingContent = { RadioButton(mode == theme, onClick = null) },
                    modifier = Modifier.selectable(mode == theme) { container.uiPrefs.setThemeMode(mode) },
                )
            }
            Line(Icons.Rounded.Person, "Account", account?.let { "${it.user} op ${it.host}" }, actions::showAccount)
            Line(Icons.Rounded.Refresh, "Opnieuw zoeken naar bestanden", null) { container.mediaIndex.refresh(true) }
            Line(Icons.Rounded.CleaningServices, "Tijdelijke bestanden en miniaturen wissen", null, container::clearCacheNow)
            Line(Icons.Rounded.Logout, "Uitloggen", null) { leaving = true }
            Updates(container)
            Line(Icons.Rounded.Info, "Over Nasi", "Versie ${System.getProperty("nasi.version") ?: "ontwikkelversie"} en licenties") {
                about = true
            }
        }
    }
    if (about) AboutDialog { about = false }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text("Uitloggen?") },
            text = { Text("Je inloggegevens en alles wat Nasi op deze computer bewaarde gaan weg. Downloads blijven.") },
            confirmButton = { TextButton(onClick = { leaving = false; container.signOutNow() }) { Text("Uitloggen") } },
            dismissButton = { TextButton(onClick = { leaving = false }) { Text("Annuleren") } },
        )
    }
}

@Composable
private fun Line(icon: ImageVector, title: String, text: String?, onClick: (() -> Unit)?) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = text?.let { { Text(it) } },
        leadingContent = { Icon(icon, null) },
        modifier = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun Updates(container: DesktopContainer) {
    val updates = container.updates
    val state by updates.state.collectAsStateWithLifecycle()
    val automatic by updates.automatic.collectAsStateWithLifecycle()
    DesktopUpdateBanner(updates, container.quit)
    val note = when (val now = state) {
        is DesktopUpdate.Checking -> "Bezig met zoeken…"
        is DesktopUpdate.UpToDate -> "Je hebt de nieuwste versie."
        is DesktopUpdate.Failed -> now.message
        else -> null
    }
    Line(Icons.Rounded.SystemUpdate, "Zoek naar een nieuwe versie", note) { updates.check() }
    ListItem(
        headlineContent = { Text("Vanzelf zoeken, eens per dag") },
        leadingContent = { Checkbox(automatic, onCheckedChange = null) },
        modifier = Modifier.toggleable(automatic, onValueChange = updates::setAutomatic),
    )
}

/** De licenties van libmpv, zoals ze bij de app zitten. */
private fun licenceText(): String {
    val folder = System.getProperty("compose.application.resources.dir")?.let { File(it, "licenties") }
        ?: return "De licentieteksten staan in de geïnstalleerde app."
    return listOf("LEESMIJ.txt", "LGPL-2.1.txt", "LGPL-3.0.txt", "GPL-3.0.txt")
        .map { File(folder, it) }.filter { it.isFile }.joinToString("\n\n\n") { it.readText() }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val text = remember { licenceText() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Over Nasi") },
        text = {
            SelectionContainer {
                Text(text, Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Sluiten") } },
    )
}
