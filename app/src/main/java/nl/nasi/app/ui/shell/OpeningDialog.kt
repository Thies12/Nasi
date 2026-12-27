package nl.nasi.app.ui.shell

import android.content.ActivityNotFoundException
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun OpeningDialog(model: ShellViewModel, onNoApp: suspend () -> Unit) {
    val opening by model.opening.collectAsStateWithLifecycle()
    val context = LocalContext.current
    when (val now = opening) {
        is Opening.Busy -> AlertDialog(
            onDismissRequest = model::dismiss,
            title = { Text("Openen…") },
            text = {
                Column {
                    Text(now.entry.name)
                    LinearProgressIndicator(progress = { now.percent / 100f })
                }
            },
            confirmButton = { TextButton(onClick = model::dismiss) { Text("Annuleren") } },
        )
        is Opening.Failed -> AlertDialog(
            onDismissRequest = model::dismiss,
            title = { Text("Openen lukte niet") },
            text = { Text(now.message) },
            confirmButton = { TextButton(onClick = { model.open(now.entry) }) { Text("Opnieuw proberen") } },
            dismissButton = { TextButton(onClick = model::dismiss) { Text("Sluiten") } },
        )
        is Opening.Ready -> LaunchedEffect(now) {
            val started = try {
                context.startActivity(now.intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
            model.dismiss()
            if (!started) onNoApp()
        }
        null -> Unit
    }
}
