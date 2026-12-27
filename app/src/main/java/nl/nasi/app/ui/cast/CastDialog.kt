package nl.nasi.app.ui.cast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.common.LocalContainer

/** Kies een tv, of bedien wat er speelt. */
@Composable
fun CastDialog(onDismiss: () -> Unit) {
    val cast = LocalContainer.current.cast
    val state by cast.state.collectAsStateWithLifecycle()
    if (!state.connected) {
        DisposableEffect(Unit) {
            cast.scan(true)
            onDispose { cast.scan(false) }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (state.connected) "Speelt op ${state.deviceName}" else "Afspelen op tv") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (state.connected) {
                    CastControls(state)
                } else {
                    Targets()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Sluiten") } },
        dismissButton = if (!state.connected) null else ({
            TextButton(onClick = {
                cast.disconnect()
                onDismiss()
            }) { Text("Stoppen met casten") }
        }),
    )
}

@Composable
private fun Targets() {
    val cast = LocalContainer.current.cast
    val state by cast.state.collectAsStateWithLifecycle()
    state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    state.targets.forEach { target ->
        ListItem(
            headlineContent = { Text(target.name) },
            leadingContent = { Icon(Icons.Rounded.Tv, null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable { cast.connect(target.id) },
        )
    }
    if (state.targets.isEmpty()) {
        Text("Zoeken naar apparaten… Zet de tv aan; telefoon en Chromecast moeten op dezelfde wifi zitten.")
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}
