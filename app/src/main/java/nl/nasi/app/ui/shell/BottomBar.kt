package nl.nasi.app.ui.shell

import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/** De tabbladen onderaan op een telefoon. [route] is waar de tab begint. */
enum class Tab(val label: String, val icon: ImageVector, val route: String) {
    START("Start", Icons.Rounded.Home, Routes.START),
    SEARCH("Zoeken", Icons.Rounded.Search, Routes.SEARCH_ALL),
    LIBRARY("Bibliotheek", Icons.Rounded.CollectionsBookmark, Routes.LIBRARY),
    FOLDERS("Mappen", Icons.Rounded.Folder, Routes.FOLDERS),
}

@Composable
fun BottomBar(current: Tab, onSelect: (Tab) -> Unit) {
    val scale = LocalDensity.current.fontScale
    val size = (12f * minOf(scale, 1.15f) / scale).sp
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == current,
                onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, null) },
                // Vier namen naast elkaar: bij heel grote letters niet verder mee, anders valt "Bibliotheek" weg.
                label = { Text(tab.label, maxLines = 1, softWrap = false, fontSize = size) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                ),
            )
        }
    }
}
