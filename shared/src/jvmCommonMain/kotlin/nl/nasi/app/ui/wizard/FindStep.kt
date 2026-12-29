package nl.nasi.app.ui.wizard

import nl.nasi.app.ui.common.LocalPlatform
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable

@Composable
fun ColumnScope.FindStep(state: WizardState, model: WizardViewModel) {
    val subnet = LocalPlatform.current.rememberSubnet()
    StepTitle("Zoek de NAS", "Zorg dat je op dezelfde wifi zit als de NAS, of typ het adres zelf in.")
    val focus = LocalFocusManager.current
    OutlinedButton(
        onClick = { model.search(subnet()) },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        enabled = !state.searching,
    ) {
        Icon(Icons.Rounded.Search, null, Modifier.padding(end = 8.dp))
        Text(if (state.searching) "Zoeken…" else "Zoek op dit netwerk")
    }
    SearchResults(state, model)
    OutlinedTextField(
        value = state.address,
        onValueChange = model::setAddress,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Adres van de NAS") },
        placeholder = { Text("Bijvoorbeeld 192.168.1.20") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onGo = {
            focus.clearFocus()
            model.testAddress()
        }),
    )
    ErrorText(state.error)
    if (state.unreachable) Unreachable()
    PushDown()
    PrimaryButton("Verbinding testen", enabled = state.address.isNotBlank(), busy = state.busy) {
        focus.clearFocus()
        model.testAddress()
    }
}

@Composable
private fun SearchResults(state: WizardState, model: WizardViewModel) {
    val found = state.found ?: return
    if (found.isEmpty()) {
        Text("Niets gevonden. Vul het adres zelf in.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Card {
        found.forEach { host ->
            ListItem(
                headlineContent = { Text(host) },
                leadingContent = { Icon(Icons.Rounded.Dns, null) },
                supportingContent = { Text("Tik om te kiezen") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable {
                    model.setAddress(host)
                    model.testAddress()
                },
            )
        }
    }
}

@Composable
private fun Unreachable() {
    ErrorText("Op dit adres reageert niets.")
    Text(
        "Thuis: controleer de wifi en het adres. Buitenshuis: zet eerst een VPN aan, " +
            "bijvoorbeeld Tailscale, en gebruik het VPN-adres van de NAS.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LocalPlatform.current.VpnButton()
}
