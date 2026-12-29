package nl.nasi.app.ui.wizard

import org.jetbrains.compose.resources.painterResource
import nl.nasi.app.res.Res
import nl.nasi.app.res.ic_nasi
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun ColumnScope.WelcomeStep(model: WizardViewModel) {
    PushDown()
    Image(
        painterResource(Res.drawable.ic_nasi),
        null,
        Modifier.size(128.dp).align(Alignment.CenterHorizontally),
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
