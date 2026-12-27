package nl.nasi.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.shell.AppRoot
import nl.nasi.app.ui.theme.NasiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Altijd donker, dus altijd lichte pictogrammen in de balken.
        val bars = SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        val container = (application as NasiApp).container
        if (savedInstanceState == null) container.updates.checkIfDue()
        setContent {
            NasiTheme {
                CompositionLocalProvider(LocalContainer provides container) { AppRoot() }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val container = (application as NasiApp).container
        if (container.account.value != null) container.music.connect()
    }
}
