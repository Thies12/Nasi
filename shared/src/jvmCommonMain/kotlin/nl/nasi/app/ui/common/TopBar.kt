package nl.nasi.app.ui.common

import nl.nasi.app.ui.theme.lineColor
import nl.nasi.app.ui.cast.CastButton
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Titelbalk met de menuknop (als het paneel dicht is) en zo nodig een terugknop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NasiTopBar(
    title: String,
    back: Boolean = false,
    menu: Boolean = true,
    cast: Boolean = false,
    search: Boolean = true,
    speakers: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val app = LocalActions.current
    Column {
        TopAppBar(
            title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge) },
            navigationIcon = {
                Row {
                    // De menuknop blijft ook in onderliggende mappen staan.
                    app.openMenu?.takeIf { menu }?.let { open -> IconButton(onClick = open) { Icon(Icons.Rounded.Menu, "Menu openen") } }
                    if (back) IconButton(onClick = app::back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Terug") }
                }
            },
            actions = {
                actions()
                app.openSearch?.takeIf { menu && search }?.let { IconButton(onClick = it) { Icon(Icons.Rounded.Search, "Zoeken") } }
                if (cast) CastButton(speakers = speakers)
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                scrolledContainerColor = MaterialTheme.colorScheme.background,
            ),
        )
        HorizontalDivider(thickness = 1.dp, color = lineColor())
    }
}
