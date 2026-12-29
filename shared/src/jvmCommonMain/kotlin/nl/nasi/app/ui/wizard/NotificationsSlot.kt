package nl.nasi.app.ui.wizard

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import nl.nasi.app.ui.common.LocalPlatform

@Composable
fun ColumnScope.NotificationsStep(model: WizardViewModel) = LocalPlatform.current.NotificationsStep(this, model)
