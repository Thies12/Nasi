package nl.nasi.app.ui.lock

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.LocalApp
import nl.nasi.app.ui.common.BackHandler

private const val MISMATCH = "De codes zijn niet gelijk. Kies opnieuw."
private const val FAILED = "Bewaren lukte niet. Probeer het opnieuw."

/** Twee keer dezelfde code kiezen, dan bewaren. */
@Composable
fun PinChooser(
    embedded: Boolean = false,
    firstTitle: String = "Kies een pincode",
    firstText: String = "Vier cijfers. Nasi vraagt ze als je de app een uur niet gebruikt hebt.",
    onDone: () -> Unit = {},
) {
    val lock = LocalApp.current.lock
    val scope = rememberCoroutineScope()
    var first by remember { mutableStateOf<String?>(null) }
    var round by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun restart(message: String?) {
        first = null
        error = message
        round++
    }

    fun save(pin: String) {
        busy = true
        scope.launch {
            val saved = withContext(Dispatchers.Default) { runCatching { lock.setPin(pin) }.isSuccess }
            busy = false
            if (saved) onDone() else restart(FAILED)
        }
    }

    fun enter(pin: String) {
        when (first) {
            null -> {
                first = pin
                error = null
                round++
            }
            pin -> save(pin)
            else -> restart(MISMATCH)
        }
    }

    val again = first != null
    BackHandler(enabled = again && !busy) { restart(null) }
    PinEntry(
        title = if (again) "Nog een keer" else firstTitle,
        text = if (again) "Typ dezelfde vier cijfers." else firstText,
        error = error,
        round = round,
        enabled = !busy,
        onPin = ::enter,
        embedded = embedded,
        footer = { if (again) TextButton(onClick = { restart(null) }, enabled = !busy) { Text("Terug") } },
    )
}
