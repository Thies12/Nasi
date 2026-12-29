package nl.nasi.app.ui.backup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.backup.BackupData
import nl.nasi.app.data.backup.BackupProgress
import nl.nasi.app.data.backup.BackupStatus
import nl.nasi.app.data.backup.nextRun

/** Groot en duidelijk hoe het ervoor staat. */
@Composable
internal fun StatusPanel(data: BackupData, progress: BackupProgress?, locked: Boolean) {
    val settings = data.settings
    val safe = data.records.count { it.status != BackupStatus.TRASHED }
    val title = when {
        progress != null -> "Bezig: ${progress.done + 1} van ${progress.total}"
        locked || !settings.enabled -> "Back-up staat uit"
        settings.lastError != null -> "Nog niet alles bewaard"
        settings.lastRun == 0L -> "Nog geen back-up"
        else -> "Alles is bewaard"
    }
    Panel(calmTint) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        if (progress != null) {
            LinearProgressIndicator(
                progress = { progress.done.toFloat() / progress.total.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = calmTint.second,
                drawStopIndicator = {},
            )
        }
        Text("${photos(safe)} veilig op de NAS", style = MaterialTheme.typography.titleLarge)
        val last = if (settings.lastRun == 0L) "nog nooit" else formatMoment(settings.lastRun)
        Text("Laatste back-up: $last" + settings.lastResult?.let { " ($it)" }.orEmpty())
        if (settings.enabled && !locked) {
            val next = nextRun(System.currentTimeMillis(), settings.hour, settings.minute)
            Text("Volgende keer: ${formatMoment(next)}, als er wifi is")
        }
        settings.lastError?.takeIf { !locked && progress == null }?.let {
            Text(it, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
internal fun WarningPanel(text: String) {
    Panel(askTint) { Text(text, style = MaterialTheme.typography.titleMedium) }
}

@Composable
internal fun LockedPanel() {
    Panel(askTint) {
        Text("Deze testversie kijkt alleen", style = MaterialTheme.typography.titleLarge)
        Text("Back-up staat hier uit, zodat er niets op jullie NAS verandert.")
    }
}
