package nl.nasi.app.ui.wizard

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import nl.nasi.app.R

@Composable
fun ColumnScope.WelcomeStep(model: WizardViewModel) {
    PushDown()
    Image(
        painterResource(R.drawable.ic_launcher_foreground),
        null,
        Modifier.size(240.dp).align(Alignment.CenterHorizontally),
    )
    StepTitle(
        "Welkom bij Nasi",
        "Bekijk je foto's, video's en muziek die op de NAS staan. Zet er ook nieuwe bestanden op, " +
            "of haal ze naar dit apparaat. We stellen het in een paar stappen in.",
        centered = true,
    )
    PushDown()
    PrimaryButton("Beginnen") { model.go(WizardStep.FIND) }
}
