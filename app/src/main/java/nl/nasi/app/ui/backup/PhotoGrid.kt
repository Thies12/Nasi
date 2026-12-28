package nl.nasi.app.ui.backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.common.tileColumns

/** Raster met foto's; op een breed scherm grotere tegels, zeker als het er weinig zijn. */
@Composable
internal fun PhotoGrid(count: Int, wide: Boolean, modifier: Modifier, content: LazyGridScope.() -> Unit) {
    BoxWithConstraints(modifier) {
        val cells = if (wide) GridCells.Fixed(tileColumns((maxWidth - 24.dp).value, count)) else GridCells.Adaptive(110.dp)
        LazyVerticalGrid(
            cells,
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content,
        )
    }
}
