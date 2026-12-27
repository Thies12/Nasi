package nl.nasi.app.ui.common

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.LocalIndication
import androidx.compose.animation.core.animateFloatAsState
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.data.nas.NasEntry

/** Groot plaatje met eventueel een titel eronder. [progress] is hoe ver een video gekeken is (0..1). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PosterCard(
    entry: NasEntry,
    ratio: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = entry.name,
    subtitle: String? = null,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
    progress: Float? = null,
    overlay: @Composable () -> Unit = {},
) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && motionAllowed()) 0.95f else 1f, label = "indrukken")
    Column(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(MaterialTheme.shapes.medium)
            .combinedClickable(
                interactionSource = touches,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .semantics {
                contentDescription = entry.name
                if (isSelected) selected = true
            },
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(ratio).clip(MaterialTheme.shapes.medium)) {
            Thumbnail(entry, Modifier.fillMaxSize())
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp),
                    drawStopIndicator = {},
                )
            }
            if (isSelected) SelectedMark()
            overlay()
        }
        if (title != null) {
            Text(
                title,
                Modifier.padding(start = 2.dp, top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (subtitle != null) {
            Text(
                subtitle,
                Modifier.padding(start = 2.dp, bottom = 2.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Niet als iemand animaties op het apparaat heeft uitgezet. */
@Composable
private fun motionAllowed(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
}

@Composable
private fun SelectedMark() {
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().background(accent.copy(alpha = 0.25f)).border(3.dp, accent, MaterialTheme.shapes.medium)) {
        Icon(Icons.Rounded.CheckCircle, null, Modifier.align(Alignment.TopEnd).padding(6.dp), tint = accent)
    }
}
