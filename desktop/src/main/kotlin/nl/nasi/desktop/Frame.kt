package nl.nasi.desktop

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import nl.nasi.app.ui.common.DesktopBack
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.LocalPlatform
import nl.nasi.app.ui.theme.NasiTheme
import nl.nasi.app.ui.theme.ThemeMode
import nl.nasi.app.ui.theme.isNasiDark
import nl.nasi.app.ui.wizard.WizardScreen

/**
 * De hele inhoud van het venster. [windowsDark] zegt of Windows nu donker staat; [onDark] meldt hoe Nasi
 * getoond wordt, voor de titelbalk.
 */
@Composable
fun NasiContent(
    container: DesktopContainer,
    windowsDark: Boolean,
    search: Flow<Unit>,
    onDark: @Composable (Boolean) -> Unit = {},
) {
    val mode by container.uiPrefs.themeMode.collectAsStateWithLifecycle()
    val shown = when {
        mode != ThemeMode.SYSTEM -> mode
        windowsDark -> ThemeMode.DARK
        else -> ThemeMode.LIGHT
    }
    NasiTheme(shown) {
        onDark(isNasiDark())
        val owner = remember { RootOwner() }
        CompositionLocalProvider(
            LocalContainer provides container,
            LocalPlatform provides DesktopUi,
            LocalViewModelStoreOwner provides owner,
        ) {
            Surface(Modifier.fillMaxSize().mouseBack(), color = MaterialTheme.colorScheme.background) {
                val account by container.account.collectAsStateWithLifecycle()
                if (account == null) WizardScreen() else DesktopShell(container, search)
            }
        }
    }
}

/** De zijknop "terug" van de muis. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.mouseBack(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press && event.button == PointerButton.Back) DesktopBack.handle()
        }
    }
}
