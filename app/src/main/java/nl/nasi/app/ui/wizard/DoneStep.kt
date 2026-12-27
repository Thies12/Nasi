package nl.nasi.app.ui.wizard

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ColumnScope.DoneStep(state: WizardState, model: WizardViewModel) {
    Icon(Icons.Rounded.CheckCircle, null, Modifier.size(96.dp), tint = MaterialTheme.colorScheme.primary)
    StepTitle("Klaar!", "Nasi kijkt nu welke foto's, video's en muziek er zijn. Dat kan even duren.")
    ErrorText(state.error)
    PushDown()
    PrimaryButton("Aan de slag", busy = state.busy, onClick = model::finish)
}
