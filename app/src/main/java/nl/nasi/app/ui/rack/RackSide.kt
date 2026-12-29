package nl.nasi.app.ui.rack

import nl.nasi.app.ui.theme.SongDivider
import androidx.compose.material3.LocalContentColor
import nl.nasi.app.ui.theme.thinBorder
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import nl.nasi.app.data.library.trackOf
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.theme.Tint
import nl.nasi.app.ui.theme.tintFor

/**
 * Rechts naast de bak op een breed scherm: titel, knoppen en wat erop staat. [swipe] komt op de kop,
 * zodat je daar ook kunt bladeren; in de lijst blijft slepen de lijst schuiven.
 */
@Composable
internal fun RackSide(
    item: RackItem,
    film: Boolean,
    swipe: Modifier,
    modifier: Modifier,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onPlayFrom: (Int) -> Unit,
) {
    val tint = tintFor(item.colorPath)
    Surface(
        modifier,
        shape = MaterialTheme.shapes.large,
        color = tint.base,
        contentColor = tint.on,
        border = thinBorder(),
    ) {
        Column {
            SideHead(item, tint, swipe, onOpen, onPlay)
            if (film && item.files.size == 1) {
                Picture(item, Modifier.weight(1f).fillMaxWidth(), onPlay)
            } else {
                Contents(item, Modifier.weight(1f).fillMaxWidth(), onPlayFrom)
            }
        }
    }
}

@Composable
private fun SideHead(item: RackItem, tint: Tint, modifier: Modifier, onOpen: () -> Unit, onPlay: () -> Unit) {
    Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            item.title,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotEmpty()) {
            Text(item.subtitle, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (item.detail.isNotEmpty()) Text(item.detail, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onPlay,
                modifier = Modifier.heightIn(min = 52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = tint.on, contentColor = tint.base),
            ) {
                Icon(Icons.Rounded.PlayArrow, null)
                Text("Afspelen")
            }
            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier.heightIn(min = 52.dp),
                border = BorderStroke(1.dp, tint.on.copy(alpha = 0.6f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = tint.on),
            ) { Text("Openen") }
        }
    }
}

/** Een losse film: de poster of het beeld zo groot als het past. */
@Composable
private fun Picture(item: RackItem, modifier: Modifier, onPlay: () -> Unit) {
    val cover = item.cover ?: return
    val ratio = if (cover.kind == FileKind.IMAGE) 2f / 3f else 16f / 9f
    Box(modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), contentAlignment = Alignment.Center) {
        Thumbnail(
            cover,
            Modifier.aspectRatio(ratio).clip(MaterialTheme.shapes.medium)
                .clickable(onClickLabel = "Afspelen", onClick = onPlay)
                .semantics { contentDescription = item.title },
        )
    }
}

/** De nummers of afleveringen; tikken speelt vanaf daar. */
@Composable
private fun Contents(item: RackItem, modifier: Modifier, onPlayFrom: (Int) -> Unit) {
    val tags by LocalContainer.current.tags.tags.collectAsStateWithLifecycle()
    LazyColumn(modifier.padding(bottom = 8.dp)) {
        itemsIndexed(item.files) { index, entry ->
            val track = if (entry.kind == FileKind.AUDIO) trackOf(entry, tags[entry.path.toUriString()]) else null
            if (index > 0 && track != null) SongDivider(LocalContentColor.current, start = 52.dp)
            ContentRow(entry, track?.number ?: (index + 1), track?.title) { onPlayFrom(index) }
        }
    }
}

@Composable
private fun ContentRow(entry: NasEntry, number: Int, title: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Afspelen", onClick = onClick)
            .heightIn(min = 56.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$number", Modifier.widthIn(min = 36.dp).padding(end = 8.dp), style = MaterialTheme.typography.labelLarge)
        Text(
            title ?: entry.name.substringBeforeLast('.'),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
