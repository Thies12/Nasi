package nl.nasi.app.ui.folder

import nl.nasi.app.ui.common.wheelRow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.displayName

/** "Mijn map > Foto's > Zomer": tik om terug te gaan naar een hogere map. */
@Composable
fun Breadcrumb(folder: NasPath) {
    val actions = LocalActions.current
    val account by LocalContainer.current.account.collectAsStateWithLifecycle()
    val trail = generateSequence(folder) { it.parent }.toList().reversed()
    val scroll = rememberScrollState()
    LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Row(
        Modifier.fillMaxWidth().wheelRow(scroll).horizontalScroll(scroll).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        trail.forEachIndexed { index, step ->
            if (index > 0) Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            val here = step == folder
            TextButton(onClick = { actions.openFolder(step) }, enabled = !here) {
                Text(
                    step.displayName(account),
                    color = if (here) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
