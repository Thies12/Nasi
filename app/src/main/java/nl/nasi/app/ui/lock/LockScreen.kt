package nl.nasi.app.ui.lock

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import nl.nasi.app.LocalApp

/** De app is op slot: pincode of vingerafdruk. */
@Composable
fun LockScreen() {
    val lock = LocalApp.current.lock
    PinGate(
        title = "Nasi is op slot",
        text = "Typ je pincode.",
        attempt = lock::unlock,
        onFingerprint = rememberFingerprintKey(),
        footer = { ForgotPin() },
    )
}

/**
 * Null als openen met vingerafdruk niet kan of uit staat. Vraagt er zelf om als het slot in beeld komt,
 * maar niet opnieuw nadat je het wegtikte.
 */
@Composable
private fun rememberFingerprintKey(): (() -> Unit)? {
    val lock = LocalApp.current.lock
    val activity = LocalActivity.current
    val prompt = rememberFingerprintPrompt()
    val usable = rememberFingerprintAvailable() && lock.fingerprint
    var declined by rememberSaveable { mutableStateOf(false) }
    val ask = { prompt.show(onSuccess = lock::unlockWithFingerprint, onDeclined = { declined = true }) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (!declined && lock.fingerprint && activity != null && fingerprintAvailable(activity)) ask()
    }
    // Uit beeld geweest: de volgende keer weer vanzelf. Draaien telt niet.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (activity?.isChangingConfigurations != true) declined = false
    }
    return if (usable) ask else null
}

/** Vergeten: uitloggen en weer inloggen met het NAS-account. */
@Composable
private fun ForgotPin() {
    val container = LocalApp.current
    var asking by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { asking = true }) { Text("Pincode vergeten?") }
    if (!asking) return
    AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("Pincode vergeten?") },
        text = {
            Text(
                "Je logt dan uit en weer in met je account van de NAS, en kiest een nieuwe pincode. " +
                    "Je bestanden op de NAS en de kopieën van de fotoback-up blijven staan. Lopende uploads stoppen.",
            )
        },
        confirmButton = {
            TextButton(onClick = {
                asking = false
                container.signOutNow()
            }) { Text("Uitloggen") }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text("Terug") } },
    )
}
