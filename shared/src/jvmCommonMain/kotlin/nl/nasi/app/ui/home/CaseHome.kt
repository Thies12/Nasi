package nl.nasi.app.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import nl.nasi.app.data.library.Catalog
import nl.nasi.app.ui.common.Loading
import nl.nasi.app.ui.common.LocalRackCount
import nl.nasi.app.ui.common.computed
import nl.nasi.app.ui.rack.RackView
import nl.nasi.app.ui.rack.rackItems
import nl.nasi.app.ui.update.UpdateBanner

/** Muziek of film als bak met cd's of videobanden, met de titel erboven. */
@Composable
fun CaseHome(kind: HomeKind, share: String, catalog: Catalog, error: String?, modifier: Modifier = Modifier) {
    val items = computed("rack-$kind-$share", catalog) { rackItems(catalog, share, kind) }
    CountRack()
    Column(modifier.fillMaxWidth()) {
        UpdateBanner()
        if (error != null) ScanError(error)
        HomeHeader(kind, pills = false)
        when {
            items == null -> Loading()
            items.isEmpty() -> HomeEmpty(Modifier.weight(1f))
            else -> RackView(kind, share, items, Modifier.weight(1f))
        }
    }
}

/** Meldt de bak aan zolang hij in beeld staat. */
@Composable
private fun CountRack() {
    val racks = LocalRackCount.current
    DisposableEffect(racks) {
        racks.intValue++
        onDispose { racks.intValue-- }
    }
}
