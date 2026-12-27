package nl.nasi.app.ui.wizard

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Waar op een groot scherm alles in een kaartje staat. */
val LocalWizardCard = staticCompositionLocalOf { false }

/** Duwt wat volgt naar de onderkant van een telefoonscherm. */
@Composable
fun ColumnScope.PushDown() {
    if (!LocalWizardCard.current) Spacer(Modifier.weight(1f))
}

@Composable
fun StepTitle(title: String, text: String, centered: Boolean = false) {
    val align = if (centered) TextAlign.Center else TextAlign.Start
    Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineMedium, textAlign = align)
    Text(text, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = align)
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, busy: Boolean = false, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 4.dp), enabled = enabled && !busy) {
        Row {
            if (busy) CircularProgressIndicator(Modifier.padding(end = 12.dp).size(20.dp), strokeWidth = 2.dp)
            Text(text)
        }
    }
}

@Composable
fun ErrorText(text: String?) {
    if (text == null) return
    Text(
        text,
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.error,
    )
}
