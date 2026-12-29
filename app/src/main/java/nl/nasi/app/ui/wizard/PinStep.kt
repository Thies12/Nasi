package nl.nasi.app.ui.wizard

import androidx.compose.runtime.Composable
import nl.nasi.app.ui.lock.PinChooser

/** De laatste echte stap: een pincode kiezen. */
@Composable
fun PhonePinStep(model: WizardViewModel) {
    PinChooser(embedded = true) { model.go(WizardStep.DONE) }
}
