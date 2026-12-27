package nl.nasi.app.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.shell.Routes

private class Tile(val label: String, val color: Color, val onClick: () -> Unit)

/** Recente zoekopdrachten en gekleurde tegels om te bladeren. */
@Composable
fun BeforeTyping(onSearch: (String) -> Unit) {
    val container = LocalContainer.current
    val actions = LocalActions.current
    val recent by container.uiPrefs.recentSearches.collectAsStateWithLifecycle()
    val account by container.account.collectAsStateWithLifecycle()
    fun page(label: String, color: Long, route: String) = Tile(label, Color(color)) { actions.openPage(route) }
    val tiles = listOfNotNull(
        page("Films", 0xFF7A2E55, Routes.videos(0)),
        page("Series", 0xFF4B3A8F, Routes.videos(1)),
        page("Artiesten", 0xFF1F5C52, Routes.music(0)),
        page("Albums", 0xFF8A4A1F, Routes.music(1)),
        page("Foto's per jaar", 0xFF1F4E79, Routes.photos(0)),
        account?.let { Tile("Mijn map", Color(0xFF35543A)) { actions.openFolder(it.personalRoot) } },
        account?.sharedRoot?.let { Tile("Gezamenlijk", Color(0xFF6B5B1E)) { actions.openFolder(it) } },
    )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 600.dp) 4 else 2
        LazyColumn(Modifier.fillMaxSize()) {
            if (recent.isNotEmpty()) {
                item { Heading("Onlangs gezocht") }
                items(recent.size) { index ->
                    val text = recent[index]
                    ListItem(
                        headlineContent = { Text(text) },
                        leadingContent = { Icon(Icons.Rounded.History, null) },
                        trailingContent = {
                            IconButton(onClick = { container.uiPrefs.removeSearch(text) }) {
                                Icon(Icons.Rounded.Close, "$text verwijderen uit de lijst")
                            }
                        },
                        modifier = Modifier.clickable { onSearch(text) },
                    )
                }
            }
            item { Heading("Bladeren") }
            val rows = tiles.chunked(columns)
            items(rows.size) { row ->
                Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows[row].forEach { tile ->
                        Box(
                            Modifier.weight(1f).heightIn(min = 88.dp).clip(MaterialTheme.shapes.medium)
                                .background(tile.color).clickable(onClick = tile.onClick).padding(12.dp),
                        ) {
                            Text(tile.label, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        }
                    }
                    repeat(columns - rows[row].size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(16.dp), style = MaterialTheme.typography.titleLarge)
}
