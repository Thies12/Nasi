package nl.nasi.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.Thumbnail
import nl.nasi.app.ui.theme.Retro

/** Het plaatje van een bestand; zonder plaatje een wit velletje met de soort erop. */
@Composable
fun FilePicture(entry: NasEntry, modifier: Modifier = Modifier) {
    if (entry.kind.isMedia) {
        Thumbnail(entry, modifier)
        return
    }
    // Papier blijft wit, ook in donker.
    Box(modifier.background(Color.White), contentAlignment = Alignment.Center) {
        Text(
            paperLabel(entry.path.extension),
            Modifier.fillMaxWidth().background(Retro.Terracotta).padding(vertical = 2.dp),
            color = Retro.Cream,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

private fun paperLabel(extension: String): String = when (extension) {
    "pdf" -> "PDF"
    "doc", "docx", "odt" -> "DOC"
    "xls", "xlsx", "ods", "csv" -> "XLS"
    "ppt", "pptx", "odp" -> "PPT"
    else -> extension.uppercase().take(4)
}
