package nl.nasi.app.ui.update

import nl.nasi.app.ui.theme.thinBorder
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.update.Release
import nl.nasi.app.data.update.UpdateState
import nl.nasi.app.data.update.plainNotes
import nl.nasi.app.ui.common.LocalContainer

/** "Nieuwe versie klaar" met uitleg en voortgang. Toont niets als er niets is. */
@Composable
fun UpdateBanner() {
    val updates = LocalContainer.current.updates
    val state by updates.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    when (val now = state) {
        is UpdateState.Available -> Banner(now.release, now.message, now.isError) {
            Button(onClick = updates::update) { Text("Bijwerken") }
        }
        is UpdateState.Downloading -> Banner(now.release, "Downloaden: ${now.percent}%") {
            LinearProgressIndicator(progress = { now.percent / 100f }, Modifier.fillMaxWidth())
        }
        is UpdateState.NeedsPermission -> Banner(
            now.release,
            "Android moet eerst toestaan dat Nasi apps installeert. Zet bij \"onbekende apps\" de schakelaar aan " +
                "en kom terug.",
        ) {
            // Terug uit de instellingen: meteen verder als het nu mag.
            LifecycleResumeEffect(Unit) {
                if (context.packageManager.canRequestPackageInstalls()) updates.update()
                onPauseOrDispose {}
            }
            Button(onClick = { context.startActivity(updates.permissionIntent()) }) { Text("Instellingen openen") }
        }
        is UpdateState.Installing -> Banner(now.release, "Installeren… Android kan om een bevestiging vragen. Daarna sluit Nasi; open de app opnieuw.") {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        else -> Unit
    }
}

@Composable
private fun Banner(release: Release, message: String?, isError: Boolean = false, action: @Composable () -> Unit) {
    // Een effen vlak met een donker kader in plaats van een grijze kaart.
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
            if (message != null) {
                val colors = MaterialTheme.colorScheme
                Text(message, Modifier.padding(top = 8.dp), color = if (isError) colors.error else colors.primary)
            }
            Column(Modifier.padding(top = 12.dp)) { action() }
        }
    }
}
