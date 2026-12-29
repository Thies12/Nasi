package nl.nasi.app.ui.shell

import nl.nasi.app.ui.theme.lineColor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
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
 * het zijmenu. Terug staat op het scherm zelf ([nl.nasi.app.ui.common.BackButton]), zodat de schakelaar overal
 * even breed is.
 */
@Composable
fun HomeTopBar(speakers: Boolean = true, search: Boolean = true) {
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
            Box(Modifier.weight(1f).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                if (account?.sharedRoot != null) {
                    ShareSwitch(shared, { container.showShared.value = it }, Modifier.widthIn(max = 220.dp).fillMaxWidth())
                }
            }
            if (search) IconButton(onClick = { actions.openPage(Routes.SEARCH_ALL) }) { Icon(Icons.Rounded.Search, "Zoeken") }
            else Spacer(Modifier.size(48.dp))
            CastButton(speakers = speakers)
        }
        HorizontalDivider(thickness = 1.dp, color = lineColor())
    }
}
