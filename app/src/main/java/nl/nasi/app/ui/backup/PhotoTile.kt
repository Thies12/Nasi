package nl.nasi.app.ui.backup

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.backup.BackupRecord
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.lineColor

/** Het bestand zoals het op de NAS staat. */
internal fun BackupRecord.entry(): NasEntry = NasEntry(nasPath, false, nasSize, taken)

/** Een foto vanaf de NAS met een vinkje als hij gekozen is, en onderin eventueel een [label]. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PhotoTile(
    record: BackupRecord,
    chosen: Boolean,
    chosenLabel: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    label: String? = null,
    error: String? = null,
) {
    val border = if (chosen) Retro.Petrol else lineColor()
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics {
                contentDescription = record.name
                selected = chosen
            },
    ) {
        Thumbnail(record.entry(), Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().border(if (chosen) 4.dp else 1.dp, border, MaterialTheme.shapes.medium))
        if (chosen) Strip("✓ $chosenLabel", Retro.Petrol, Modifier.align(Alignment.BottomCenter))
        else if (label != null) Strip(label, Retro.Ink, Modifier.align(Alignment.BottomCenter))
        if (error != null) Strip(error, MaterialTheme.colorScheme.error, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun Strip(text: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().background(color).padding(4.dp),
        color = Retro.Cream,
        style = MaterialTheme.typography.labelLarge,
        textAlign = TextAlign.Center,
        maxLines = 2,
    )
}
