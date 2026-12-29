package nl.nasi.app.ui.wizard

import nl.nasi.app.ui.common.BackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import nl.nasi.app.ui.common.LocalContainer

/** De instelhulp bij de eerste start en na uitloggen. */
@Composable
fun WizardScreen() {
    val container = LocalContainer.current
    val model = viewModel { WizardViewModel(container, createSavedStateHandle()) }
    val state by model.state.collectAsStateWithLifecycle()
    BackHandler(enabled = state.step > WizardStep.WELCOME, onBack = model::back)
    BoxWithConstraints(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        // Tablet: een kaartje in het midden. Telefoon: het hele scherm, knop onderaan.
        val card = maxWidth >= 600.dp && maxHeight >= 600.dp
        val frame = if (card) {
            Modifier.padding(24.dp).widthIn(max = 520.dp).fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large)
        } else {
            Modifier.widthIn(max = 520.dp).fillMaxSize()
        }
        CompositionLocalProvider(LocalWizardCard provides card) {
            Column(frame) {
                Header(state.step, model.steps, model::back)
                AnimatedContent(
                    targetState = state.step,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "stap",
                    modifier = Modifier.weight(1f, fill = !card),
                ) { step -> StepPage(step, state, model) }
            }
        }
    }
}

@Composable
private fun StepPage(step: WizardStep, state: WizardState, model: WizardViewModel) {
    val card = LocalWizardCard.current
    BoxWithConstraints(if (card) Modifier.fillMaxWidth() else Modifier.fillMaxSize()) {
        val viewport = if (card) 0.dp else maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = viewport)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (step) {
                WizardStep.WELCOME -> WelcomeStep(model)
                WizardStep.FIND -> FindStep(state, model)
                WizardStep.LOGIN -> LoginStep(state, model)
                WizardStep.SHARES -> SharesStep(state, model)
                WizardStep.NOTIFICATIONS -> NotificationsStep(model)
                WizardStep.PIN -> PinStep(model)
                WizardStep.DONE -> DoneStep(state, model)
            }
        }
    }
}

@Composable
private fun Header(step: WizardStep, steps: List<WizardStep>, onBack: () -> Unit) {
    // Een overgeslagen stap kan heel even in beeld zijn: dan telt de volgende.
    val number = steps.count { it < step } + 1
    val total = steps.size
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (step > WizardStep.WELCOME) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug") }
        }
        Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            Text(
                "Stap $number van $total",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(
                progress = { number / total.toFloat() },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                drawStopIndicator = {},
            )
        }
    }
}
