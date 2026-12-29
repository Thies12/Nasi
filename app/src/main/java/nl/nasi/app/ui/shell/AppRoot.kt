package nl.nasi.app.ui.shell

import nl.nasi.app.LocalApp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import nl.nasi.app.data.lock.LockState
import nl.nasi.app.ui.lock.LockScreen
import nl.nasi.app.ui.lock.PinSetupScreen
import nl.nasi.app.ui.wizard.WizardScreen

private const val APP = "app"

/** Zo vaak wordt onthouden dat de app in gebruik is; voor als Android hem zomaar afsluit. */
private const val TOUCH_EVERY_MS = 60_000L

/**
 * Zonder account de instelhulp, anders de app achter het slot. Op slot bestaat de app niet op het scherm,
 * zodat ook geen vensters ervan zichtbaar blijven.
 */
@Composable
fun AppRoot() {
    val container = LocalApp.current
    val account by container.account.collectAsStateWithLifecycle()
    val kept = rememberAppState(account?.user)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            account == null -> WizardScreen()
            container.lock.state == LockState.NO_PIN -> PinSetupScreen()
            container.lock.state == LockState.LOCKED -> LockScreen()
            else -> {
                KeepOpen()
                kept.SaveableStateProvider(APP) { MainShell() }
            }
        }
    }
}

/** Waar je was, om na het openen terug te komen; vergeten bij uitloggen of een andere gebruiker. */
@Composable
private fun rememberAppState(user: String?): SaveableStateHolder {
    val holder = rememberSaveableStateHolder()
    var owner by rememberSaveable { mutableStateOf(user) }
    LaunchedEffect(user) {
        if (owner != user) holder.removeState(APP)
        owner = user
    }
    return holder
}

/** Zolang de app in beeld is gaat hij niet op slot: het uur begint steeds opnieuw. */
@Composable
private fun KeepOpen() {
    val container = LocalApp.current
    val lifecycle = LocalLifecycleOwner.current
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                container.lock.touch()
                delay(TOUCH_EVERY_MS)
            }
        }
    }
}
