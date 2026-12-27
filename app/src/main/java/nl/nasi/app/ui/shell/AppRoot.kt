package nl.nasi.app.ui.shell

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.wizard.WizardScreen

/** Zonder account de instelhulp, anders de app. */
@Composable
fun AppRoot() {
    val account by LocalContainer.current.account.collectAsStateWithLifecycle()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (account == null) WizardScreen() else MainShell()
    }
}
