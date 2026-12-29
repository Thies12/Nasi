package nl.nasi.app.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.shell.OvalSwitch
import nl.nasi.app.ui.shell.SwitchHalf

/** Schakelaar tussen mappen of posters en cd's of videobanden. Foto's en Bestanden hebben er geen. */
@Composable
fun ViewSwitch(kind: HomeKind, modifier: Modifier = Modifier) {
    val (plain, cases) = when (kind) {
        HomeKind.MUSIC -> SwitchHalf("Mappen", Icons.Rounded.Folder) to SwitchHalf("Cd's", Icons.Rounded.Album)
        HomeKind.FILM -> SwitchHalf("Posters", Icons.Rounded.GridView) to SwitchHalf("Banden", Icons.Rounded.VideoLibrary)
        HomeKind.PHOTOS, HomeKind.FILES -> return
    }
    val prefs = LocalContainer.current.uiPrefs
    val shown by prefs.caseViews.collectAsStateWithLifecycle()
    OvalSwitch(
        plain,
        cases,
        rightSelected = kind in shown,
        onChange = { prefs.setCaseView(kind, it) },
        modifier = modifier.width(148.dp),
    )
}
