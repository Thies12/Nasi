package nl.nasi.app.ui.backup

import nl.nasi.app.ui.theme.thinBorder
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.theme.Retro
import nl.nasi.app.ui.theme.Tint

private val trashTint = Tint(Retro.Terracotta, Retro.Cream, Retro.Mustard, Retro.Ink)

/** Twee even grote vlakken: alles houden, of wat niet gekozen is naar de prullenbak. */
@Composable
internal fun ReviewButtons(remove: Int, keep: Int, enabled: Boolean, onKeepAll: () -> Unit, onTrash: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val half = Modifier.weight(1f).fillMaxHeight()
        Choices(remove, keep, enabled, half, onKeepAll, onTrash)
    }
}

/** Op een breed scherm dezelfde knoppen onder elkaar, in een kolom rechts. */
@Composable
internal fun ReviewColumn(remove: Int, keep: Int, enabled: Boolean, onKeepAll: () -> Unit, onTrash: () -> Unit) {
    Column(Modifier.width(240.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Choices(remove, keep, enabled, Modifier.fillMaxWidth().heightIn(min = 140.dp), onKeepAll, onTrash)
    }
}

@Composable
private fun Choices(remove: Int, keep: Int, enabled: Boolean, size: Modifier, onKeepAll: () -> Unit, onTrash: () -> Unit) {
    ChoiceBlock(Icons.Rounded.Favorite, "Alles houden", "Blijft op de NAS", calmTint, enabled, size, onKeepAll)
    if (remove > 0) {
        val rest = if (keep > 0) "$keep houden" else "30 dagen terug te halen"
        ChoiceBlock(Icons.Rounded.Delete, "$remove weg", rest, trashTint, enabled, size, onTrash)
    }
}

@Composable
private fun ChoiceBlock(
    icon: ImageVector,
    title: String,
    detail: String,
    tint: Tint,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.alpha(if (enabled) 1f else 0.5f),
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        color = tint.base,
        contentColor = tint.on,
        border = thinBorder(),
    ) {
        Column(
            Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, null, Modifier.size(28.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(detail, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
        }
    }
}
