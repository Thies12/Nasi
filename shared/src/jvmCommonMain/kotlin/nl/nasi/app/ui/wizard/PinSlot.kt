package nl.nasi.app.ui.wizard

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import nl.nasi.app.ui.common.LocalPlatform

@Composable
fun ColumnScope.PinStep(model: WizardViewModel) = LocalPlatform.current.PinStep(this, model)
