package nl.nasi.app.ui.lock

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** Of er een vingerafdruk of gezicht ingesteld is dat de app kan gebruiken. */
fun fingerprintAvailable(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(BiometricManager::class.java)
    val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
    } else {
        @Suppress("DEPRECATION")
        manager.canAuthenticate()
    }
    result == BiometricManager.BIOMETRIC_SUCCESS
}.getOrDefault(false)

/** Kijkt opnieuw als je terugkomt, bijvoorbeeld uit de instellingen van de telefoon. */
@Composable
fun rememberFingerprintAvailable(): Boolean {
    val context = LocalContext.current
    var available by remember { mutableStateOf(fingerprintAvailable(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { available = fingerprintAvailable(context) }
    return available
}

/** Het venster van Android voor vingerafdruk of gezicht; [context] moet van de activiteit zijn. */
class FingerprintPrompt(private val context: Context) {
    private var signal: CancellationSignal? = null

    /** [onDeclined] niet als de app het venster zelf sluit. */
    fun show(onSuccess: () -> Unit, onDeclined: () -> Unit) {
        cancel()
        val current = CancellationSignal().also { signal = it }
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (!current.isCanceled) onDeclined()
            }
        }
        // Lukt het niet, dan blijft de pincode over.
        runCatching { build(onDeclined).authenticate(current, context.mainExecutor, callback) }
    }

    fun cancel() {
        signal?.cancel()
        signal = null
    }

    private fun build(onDeclined: () -> Unit): BiometricPrompt {
        val builder = BiometricPrompt.Builder(context)
            .setTitle("Nasi openen")
            .setNegativeButton("Pincode gebruiken", context.mainExecutor) { _, _ -> onDeclined() }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        }
        return builder.build()
    }
}

/** Sluit het venster als dit scherm weggaat. */
@Composable
fun rememberFingerprintPrompt(): FingerprintPrompt {
    val context = LocalContext.current
    val prompt = remember(context) { FingerprintPrompt(context) }
    DisposableEffect(prompt) { onDispose { prompt.cancel() } }
    return prompt
}
