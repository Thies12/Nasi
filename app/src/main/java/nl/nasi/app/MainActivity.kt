package nl.nasi.app

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.LocalPlatform
import nl.nasi.app.ui.shell.AppRoot
import nl.nasi.app.ui.theme.NasiTheme
import nl.nasi.app.ui.theme.isNasiDark

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_REVIEW = "nl.nasi.app.BEKIJK_BACKUP"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as NasiApp).container
        if (savedInstanceState == null) {
            container.updates.checkIfDue()
            openFromIntent(intent)
        }
        setContent {
            val mode by container.uiPrefs.themeMode.collectAsStateWithLifecycle()
            NasiTheme(mode) {
                FollowTheme()
                CompositionLocalProvider(
                    LocalContainer provides container,
                    LocalApp provides container,
                    LocalPlatform provides PhoneUi,
                ) { AppRoot() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFromIntent(intent)
    }

    /** De melding van de fotoback-up opent het keuzescherm. */
    private fun openFromIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_REVIEW, false) != true) return
        (application as NasiApp).container.backup.requestReview()
    }

    /** De pictogrammen in de balken van Android en de vensterachtergrond volgen licht of donker. */
    @Composable
    private fun FollowTheme() {
        val dark = isNasiDark()
        val background = MaterialTheme.colorScheme.background.toArgb()
        DisposableEffect(dark) {
            val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            window.setBackgroundDrawable(ColorDrawable(background))
            onDispose {}
        }
    }

    override fun onStart() {
        super.onStart()
        val container = (application as NasiApp).container
        // Eerst het slot, zodat het eerste beeld al klopt.
        container.lock.refresh()
        if (container.account.value != null) container.music.connect()
    }

    /** Vanaf nu telt het uur van het slot. */
    override fun onStop() {
        (application as NasiApp).container.lock.touch()
        super.onStop()
    }
}
