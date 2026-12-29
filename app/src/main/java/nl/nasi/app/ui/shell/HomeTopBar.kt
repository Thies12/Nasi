package nl.nasi.app.ui.shell

import nl.nasi.app.ui.theme.lineColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.cast.CastButton
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer

/**
 * Bovenbalk van de hoofdschermen en overzichten: menu, persoon of samen, zoeken en tv. Instellingen staat in
 * het zijmenu.
 */
@Composable
fun HomeTopBar(speakers: Boolean = true, back: Boolean = false, search: Boolean = true) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val account by container.account.collectAsStateWithLifecycle()
    val shared by container.showShared.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
    ) {
        Row(Modifier.padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            actions.openMenu?.let { open -> IconButton(onClick = open) { Icon(Icons.Rounded.Menu, "Menu openen") } }
            if (back) IconButton(onClick = actions::back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug") }
            Box(Modifier.weight(1f).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                if (account?.sharedRoot != null) {
                    ShareSwitch(shared, { container.showShared.value = it }, Modifier.widthIn(max = 220.dp).fillMaxWidth())
                }
            }
            if (search) IconButton(onClick = { actions.openPage(Routes.SEARCH_ALL) }) { Icon(Icons.Rounded.Search, "Zoeken") }
            CastButton(speakers = speakers)
        }
        HorizontalDivider(thickness = 1.dp, color = lineColor())
    }
}
