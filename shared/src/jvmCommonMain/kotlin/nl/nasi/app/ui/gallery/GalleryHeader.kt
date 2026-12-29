package nl.nasi.app.ui.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PhotoAlbum
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.backup.BackupReviewCard
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.home.HomeHeader
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.home.Pill
import nl.nasi.app.ui.shell.OvalSwitch
import nl.nasi.app.ui.shell.Routes
import nl.nasi.app.ui.shell.SwitchHalf

/** De weergaven van Foto's. */
internal enum class GalleryView { TIMELINE, ALBUMS, VIDEOS }

private val OPTIONS = listOf(
    SwitchHalf("Tijdlijn", Icons.Rounded.CalendarMonth),
    SwitchHalf("Albums", Icons.Rounded.PhotoAlbum),
    SwitchHalf("Video's", Icons.Rounded.Movie),
)

/** Titel, de keuze van de weergave, de weg naar de fotoback-up en wat daar te bekijken is. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GalleryHeader(personal: Boolean, view: GalleryView, onView: (GalleryView) -> Unit) {
    val actions = LocalActions.current
    Column {
        HomeHeader(HomeKind.PHOTOS, pills = false)
        // Past de knop niet naast de keuze (smal of grote letters), dan komt hij eronder.
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OvalSwitch(OPTIONS, view.ordinal, { onView(GalleryView.entries[it]) }, Modifier.width(240.dp))
            if (LocalContainer.current.hasBackup) Pill("Fotoback-up") { actions.openPage(Routes.BACKUP) }
        }
        if (personal) BackupReviewCard()
    }
}
