package nl.nasi.app.ui.cast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import nl.nasi.app.cast.PairingState
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.link.Link

/** De code van de tv overtypen. */
@Composable
fun PairingPanel(pairing: PairingState) {
    val cast = LocalContainer.current.cast
    var code by rememberSaveable(pairing.id) { mutableStateOf("") }
    val complete = code.length == Link.CODE_DIGITS
    val submit = { if (complete && !pairing.busy) cast.submitCode(code) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (pairing.ready) {
            OutlinedTextField(
                value = code,
                onValueChange = { typed -> code = typed.filter(Char::isDigit).take(Link.CODE_DIGITS) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Typ de code die op de tv staat") },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineMedium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                isError = pairing.error != null,
            )
        }
        pairing.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (pairing.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        val button = Modifier.fillMaxWidth().heightIn(min = 52.dp)
        if (pairing.ready) {
            Button(onClick = submit, modifier = button, enabled = complete && !pairing.busy) { Text("Koppelen") }
        } else if (!pairing.busy) {
            Button(onClick = { cast.connect(pairing.id) }, modifier = button) { Text("Opnieuw proberen") }
        }
        TextButton(onClick = cast::cancelPairing, modifier = Modifier.fillMaxWidth()) { Text("Annuleren") }
    }
}
