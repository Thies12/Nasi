package nl.nasi.app.ui.lock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.LocalApp
import nl.nasi.app.data.lock.PinResult
import nl.nasi.app.data.lock.countdownText

/**
 * De pincode vragen en met [attempt] controleren, met de wachttijd na te veel fouten.
 * [attempt] loopt niet op de hoofdthread.
 */
@Composable
fun PinGate(
    title: String,
    text: String,
    attempt: (String) -> PinResult,
    onOk: () -> Unit = {},
    onFingerprint: (() -> Unit)? = null,
    footer: @Composable () -> Unit = {},
) {
    val lock = LocalApp.current.lock
    val scope = rememberCoroutineScope()
    var wait by remember { mutableLongStateOf(lock.waitLeft()) }
    var wrong by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var round by remember { mutableIntStateOf(0) }
    val waiting = wait > 0

    // Elke hele seconde bijwerken zolang er gewacht moet worden.
    LaunchedEffect(waiting) {
        while (wait > 0) {
            delay((wait - 1) % 1000 + 1)
            wait = lock.waitLeft()
        }
    }

    fun handle(result: PinResult) {
        wrong = result is PinResult.Wrong && result.waitMillis == 0L
        when (result) {
            PinResult.Ok -> onOk()
            is PinResult.Wrong -> wait = result.waitMillis
            is PinResult.Wait -> wait = result.millis
        }
        round++
    }

    PinEntry(
        title = title,
        // De teller staat hier en niet bij de fout: die wordt voorgelezen bij elke verandering.
        text = if (waiting) "Probeer het over ${countdownText(wait)} opnieuw." else text,
        error = when {
            waiting -> "Te vaak een foute code."
            wrong -> "Deze code klopt niet."
            else -> null
        },
        round = round,
        enabled = !busy && !waiting,
        onPin = { pin ->
            busy = true
            scope.launch {
                val result = withContext(Dispatchers.Default) { attempt(pin) }
                busy = false
                handle(result)
            }
        },
        onFingerprint = onFingerprint,
        footer = footer,
    )
}
