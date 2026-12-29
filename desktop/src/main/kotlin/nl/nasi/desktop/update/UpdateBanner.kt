package nl.nasi.desktop.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.update.Release
import nl.nasi.app.data.update.plainNotes
import nl.nasi.app.ui.theme.thinBorder

/** "Nieuwe versie klaar" met uitleg en voortgang. Toont niets als er niets is. [quit] sluit Nasi. */
@Composable
fun DesktopUpdateBanner(updates: DesktopUpdates, quit: () -> Unit) {
    val state by updates.state.collectAsStateWithLifecycle()
    when (val now = state) {
        is DesktopUpdate.Available -> Banner(now.release, now.message) {
            Button(onClick = updates::download) { Text("Downloaden") }
        }
        is DesktopUpdate.Downloading -> Banner(now.release, "Downloaden: ${now.percent}%") {
            LinearProgressIndicator(progress = { now.percent / 100f }, Modifier.fillMaxWidth())
        }
        is DesktopUpdate.Ready -> Banner(now.release, "Gedownload en gecontroleerd. Nasi sluit en het installeren begint.") {
            Button(onClick = { if (updates.install()) quit() }) { Text("Installeren") }
        }
        else -> Unit
    }
}

@Composable
private fun Banner(release: Release, message: String?, action: @Composable () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(16.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = thinBorder(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("Nieuwe versie klaar", style = MaterialTheme.typography.titleMedium)
            Text("Versie ${release.version}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (release.notes.isNotBlank()) {
                Text(plainNotes(release.notes), Modifier.padding(top = 8.dp), maxLines = 6, overflow = TextOverflow.Ellipsis)
            }
            if (message != null) Text(message, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primary)
            Column(Modifier.padding(top = 12.dp)) { action() }
        }
    }
}
