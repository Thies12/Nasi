package nl.nasi.app.ui.music

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.library.trackOf
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.theme.Tint

/** Een nummer in de wachtrij van de speler, in de kleuren van de speler. */
@Composable
fun QueueRow(song: NasEntry, isCurrent: Boolean, tint: Tint, onClick: () -> Unit) {
    val tags by LocalContainer.current.tags.tags.collectAsStateWithLifecycle()
    val title = trackOf(song, tags[song.path.toUriString()]).title
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (isCurrent) tint.second else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { selected = isCurrent }
            .heightIn(min = 56.dp)
            .padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Thumbnail(song, Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)))
        Text(
            title,
            Modifier.padding(start = 12.dp),
            color = if (isCurrent) tint.onSecond else tint.on,
            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
