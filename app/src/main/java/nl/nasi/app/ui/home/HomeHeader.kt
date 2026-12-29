package nl.nasi.app.ui.home

import nl.nasi.app.ui.theme.thinBorder
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.shell.Routes

/** De knoppen onder de titel, om alles op een andere manier te bekijken. */
private fun browseButtons(kind: HomeKind): List<Pair<String, String>> = when (kind) {
    HomeKind.MUSIC -> listOf("Artiesten" to Routes.music(0), "Albums" to Routes.music(1), "Nummers" to Routes.music(2))
    HomeKind.FILM -> listOf("Films" to Routes.videos(0), "Series" to Routes.videos(1), "Thuisvideo's" to Routes.videos(2))
    // Foto's heeft eigen knoppen.
    HomeKind.PHOTOS -> emptyList()
    HomeKind.FILES -> listOf("Alle mappen" to Routes.FOLDERS)
}

/** Bij de thuisvideo's is er niets te kiezen tussen films en series: een platte lijst van alles. */
private val HOME_BUTTONS = listOf("Alle thuisvideo's" to Routes.videos(2))

/** Grote titel met de weergaveschakelaar ernaast en daaronder de bladerknoppen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeHeader(kind: HomeKind, pills: Boolean = true, home: Boolean = false) {
    val actions = LocalActions.current
    Column {
        // Past de schakelaar niet naast de titel (grote letters), dan komt hij eronder.
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                if (home) "Thuisvideo's" else kind.label,
                Modifier.align(Alignment.CenterVertically).semantics { heading() },
                style = MaterialTheme.typography.displayMedium,
            )
            // Thuisvideo's staan altijd als mappen, nooit als banden.
            if (!home) ViewSwitch(kind, Modifier.align(Alignment.CenterVertically))
        }
        if (pills) Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            (if (home) HOME_BUTTONS else browseButtons(kind)).forEach { (label, route) -> Pill(label) { actions.openPage(route) } }
        }
    }
}

@Composable
internal fun Pill(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = thinBorder(),
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
