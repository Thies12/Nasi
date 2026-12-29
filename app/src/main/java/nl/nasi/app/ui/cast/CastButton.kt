package nl.nasi.app.ui.cast

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.common.LocalContainer

/**
 * De knop om te casten. Niet zichtbaar op apparaten zonder Google Play-services. [speakers] is onwaar bij video's
 * en foto's: een speaker kan alleen muziek.
 */
@Composable
fun CastButton(tint: Color = Color.Unspecified, speakers: Boolean = true) {
    val state by LocalContainer.current.cast.state.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    if (!state.available) return
    IconButton(onClick = { open = true }) {
        // Op een kleurvlak blijft de opgegeven kleur; het pictogram zelf laat zien dat er verbinding is.
        val color = when {
            tint != Color.Unspecified -> tint
            state.connected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        }
        val icon = if (state.connected) Icons.Rounded.CastConnected else Icons.Rounded.Cast
        Icon(icon, if (speakers) "Afspelen op tv of speaker" else "Afspelen op tv", tint = color)
    }
    if (open) CastDialog(speakers) { open = false }
}
