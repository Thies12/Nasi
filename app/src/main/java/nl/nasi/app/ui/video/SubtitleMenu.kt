package nl.nasi.app.ui.video

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import java.util.Locale

private val DUTCH = Locale.forLanguageTag("nl-NL")

private fun nameOf(group: Tracks.Group, number: Int): String {
    val format = group.getTrackFormat(0)
    val language = format.language?.takeIf { it != "und" }?.let { Locale.forLanguageTag(it).getDisplayLanguage(DUTCH) }
    return format.label ?: language?.takeIf { it.isNotEmpty() } ?: "Ondertiteling $number"
}

/** Zet ondertiteling [group] aan, of alles uit bij null. */
private fun choose(player: Player, group: Tracks.Group?) {
    val builder = player.trackSelectionParameters.buildUpon()
        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, group == null)
    if (group != null) builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, 0))
    player.trackSelectionParameters = builder.build()
}

/** Knop met de keuze uit de ondertitelsporen. */
@Composable
fun SubtitleMenu(player: Player, groups: List<Tracks.Group>, open: Boolean, onOpen: (Boolean) -> Unit, color: Color) {
    Box {
        IconButton(onClick = { onOpen(true) }) { Icon(Icons.Rounded.Subtitles, "Ondertiteling", tint = color) }
        DropdownMenu(open, onDismissRequest = { onOpen(false) }) {
            DropdownMenuItem(
                text = { Text("Uit") },
                leadingIcon = { if (groups.none { it.isSelected }) Icon(Icons.Rounded.Check, "Gekozen") },
                onClick = {
                    choose(player, null)
                    onOpen(false)
                },
            )
            groups.forEachIndexed { index, group ->
                DropdownMenuItem(
                    text = { Text(nameOf(group, index + 1)) },
                    leadingIcon = { if (group.isSelected) Icon(Icons.Rounded.Check, "Gekozen") },
                    onClick = {
                        choose(player, group)
                        onOpen(false)
                    },
                )
            }
        }
    }
}
