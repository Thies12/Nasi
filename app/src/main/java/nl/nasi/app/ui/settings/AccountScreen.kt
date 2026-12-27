package nl.nasi.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.NasiTopBar
import nl.nasi.app.ui.common.PasswordField

@Composable
fun AccountScreen() {
    val container = LocalContainer.current
    val model = viewModel { AccountViewModel(container) }
    val form by model.state.collectAsStateWithLifecycle()
    Scaffold(topBar = { NasiTopBar("Adres en wachtwoord", back = true) }) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState())
                .padding(16.dp).widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Field("Adres van de NAS", form.address) { text -> model.edit { it.copy(address = text) } }
            Text(
                "Laat het wachtwoord leeg als het niet veranderd is.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PasswordField(form.password, { text -> model.edit { it.copy(password = text) } }, "Nieuw wachtwoord")
            Field("Gezamenlijke map op de NAS (mag leeg)", form.sharedShare) { text ->
                model.edit { it.copy(sharedShare = text) }
            }
            form.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (form.saved) Text("Getest en bewaard.", color = MaterialTheme.colorScheme.primary)
            Button(
                onClick = model::save,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                enabled = !form.busy && form.address.isNotBlank(),
            ) { Text(if (form.busy) "Testen…" else "Testen en bewaren") }
        }
    }
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true)
}
