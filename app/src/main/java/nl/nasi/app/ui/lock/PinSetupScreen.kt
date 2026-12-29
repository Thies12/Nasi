package nl.nasi.app.ui.lock

import androidx.compose.runtime.Composable

/** Voor wie al ingelogd was vóór er een slot was. Overslaan kan niet; na het kiezen gaat de app vanzelf open. */
@Composable
fun PinSetupScreen() {
    PinChooser(
        firstTitle = "Nieuw: een pincode",
        firstText = "Zo blijft de NAS veilig. Nasi vraagt de code als je de app een uur niet gebruikt hebt. Kies vier cijfers.",
    )
}
