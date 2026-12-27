package nl.nasi.app.ui.wizard

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun ColumnScope.SharesStep(state: WizardState, model: WizardViewModel) {
    var advanced by rememberSaveable { mutableStateOf(false) }
    StepTitle("Mappen controleren", "Dit zijn de mappen die Nasi gaat tonen.")
    CheckRow("Mijn map", state.personalCheck)
    CheckRow("Gezamenlijk", state.sharedCheck, "Nog niet gekozen")
    SharedPicker(state, model)
    TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "Geavanceerd verbergen" else "Geavanceerd") }
    if (advanced) {
        ShareNameField("Naam van je eigen map op de NAS", state.personalShare, model::setPersonalShare)
        ShareNameField("Naam van de gezamenlijke map op de NAS", state.sharedShare, model::setSharedShare)
        TextButton(onClick = model::checkShares) { Text("Opnieuw controleren") }
    }
    ErrorText(state.error)
    PushDown()
    PrimaryButton("Verder", enabled = state.oneShareWorks) { model.go(WizardStep.NOTIFICATIONS) }
}

@Composable
private fun CheckRow(title: String, check: ShareCheck, unknown: String = "Nog niet gecontroleerd") {
    Card {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = {
                when (check) {
                    ShareCheck.Unknown -> Text(unknown)
                    ShareCheck.Checking -> Text("Controleren…")
                    ShareCheck.Ok -> Text("Werkt")
                    is ShareCheck.Failed -> Text(check.message, color = MaterialTheme.colorScheme.error)
                }
            },
            leadingContent = {
                when (check) {
                    ShareCheck.Unknown -> Icon(Icons.Rounded.RadioButtonUnchecked, null)
                    ShareCheck.Checking -> CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    ShareCheck.Ok -> Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                    is ShareCheck.Failed -> Icon(Icons.Rounded.Error, null, tint = MaterialTheme.colorScheme.error)
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

/** Laat kiezen welke map van iedereen is. Zonder lijst van de NAS: zelf de naam intikken. */
@Composable
private fun SharedPicker(state: WizardState, model: WizardViewModel) {
    val shares = state.shares
    if (shares == null) {
        Text("De NAS geeft geen lijst van mappen. Weet je de naam van de gezamenlijke map? Vul die hier in.")
        ShareNameField("Gezamenlijke map (mag leeg)", state.sharedShare, model::setSharedShare)
        TextButton(onClick = model::checkShares) { Text("Controleren") }
        return
    }
    val others = shares.filter { it.name != state.personalShare }
    if (others.isEmpty()) return
    Text("Welke map is gezamenlijk?", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
    Card {
        others.forEach { share ->
            val selected = share.name == state.sharedShare
            ListItem(
                headlineContent = { Text(share.name) },
                supportingContent = if (share.accessible) null else ({ Text("Geen toegang") }),
                leadingContent = {
                    if (share.accessible) RadioButton(selected, onClick = null) else Icon(Icons.Rounded.Lock, null)
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable(enabled = share.accessible) {
                    model.setSharedShare(if (selected) "" else share.name)
                    model.checkShares()
                },
            )
        }
    }
}

@Composable
private fun ShareNameField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true)
}
