package nl.nasi.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.PosterCard
import nl.nasi.app.ui.common.formatDate

@Composable
fun VideosScreen() {
    val actions = LocalActions.current
    LibraryScaffold("Video's", FileKind.VIDEO, Icons.Rounded.Movie) { entries, _ ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(220.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(entries.sortedByDescending { it.modified }, key = { it.path.toUriString() }) { entry ->
                PosterCard(
                    entry = entry,
                    ratio = 16f / 9f,
                    onClick = { actions.open(entry) },
                    title = entry.name.substringBeforeLast('.'),
                    subtitle = formatDate(entry.modified),
                )
            }
        }
    }
}
