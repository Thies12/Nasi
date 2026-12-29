package nl.nasi.app.ui.wizard

import androidx.compose.foundation.layout.ColumnScope
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ColumnScope.PhoneNotificationsStep(model: WizardViewModel) {
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.go(WizardStep.DONE)
    }
    StepTitle("Meldingen", "Met een melding zie je hoe ver een upload of download is, ook als de app dicht is.")
    PushDown()
    PrimaryButton("Meldingen toestaan") {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            model.go(WizardStep.DONE)
        }
    }
    TextButton(onClick = { model.go(WizardStep.DONE) }, Modifier.fillMaxWidth()) { Text("Overslaan") }
}
