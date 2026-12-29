package nl.nasi.app.ui.wizard

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import nl.nasi.app.ui.common.PasswordField

@Composable
fun ColumnScope.LoginStep(state: WizardState, model: WizardViewModel) {
    StepTitle("Inloggen", "Gebruik de naam en het wachtwoord van je account op de NAS.")
    OutlinedTextField(
        value = state.user,
        onValueChange = model::setUser,
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Gebruikersnaam") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Next,
        ),
    )
    PasswordField(state.password, model::setPassword, "Wachtwoord", KeyboardActions(onDone = { model.login() }))
    ErrorText(state.error)
    PushDown()
    PrimaryButton("Inloggen", enabled = state.canLogin, busy = state.busy, onClick = model::login)
}
