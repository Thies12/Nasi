package nl.nasi.app.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.common.PosterCard
import nl.nasi.app.ui.common.formatMonth

private val ShareFilter.origin: Origin
    get() = when (this) {
        ShareFilter.ALL -> Origin.PHOTOS_ALL
        ShareFilter.PERSONAL -> Origin.PHOTOS_PERSONAL
        ShareFilter.SHARED -> Origin.PHOTOS_SHARED
    }

/** Alle foto's per maand, nieuwste eerst. */
@Composable
fun PhotosScreen() {
    val actions = LocalActions.current
    LibraryScaffold("Foto's", FileKind.IMAGE, Icons.Rounded.PhotoLibrary) { entries, filter ->
        val months = entries.sortedByDescending { it.modified }.groupBy { formatMonth(it.modified) }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(112.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            months.forEach { (month, photos) ->
                item(key = month, span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        month,
                        Modifier.padding(start = 4.dp, top = 16.dp, bottom = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                items(photos, key = { it.path.toUriString() }) { photo ->
                    PosterCard(photo, ratio = 1f, onClick = { actions.open(photo, origin = filter.origin) }, title = null)
                }
            }
        }
    }
}
