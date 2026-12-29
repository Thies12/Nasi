package nl.nasi.app.ui.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val LABELS = listOf("Films en series", "Thuisvideo's")

/** Bovenaan Film: kiezen tussen uitzoeken wat je kijkt en je eigen opnames. Met maar één soort staat er niets. */
@Composable
fun FilmGroupSwitch(groups: FilmGroups, showHome: Boolean, onChoose: (Boolean) -> Unit) {
    if (groups.both) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            LABELS.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = (index == 1) == showHome,
                    onClick = { onChoose(index == 1) },
                    shape = SegmentedButtonDefaults.itemShape(index, LABELS.size),
                ) { Text(label) }
            }
        }
    } else if (showHome) {
        Text(
            "Hier staan alleen thuisvideo's, geen films of series.",
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
