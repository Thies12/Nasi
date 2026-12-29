package nl.nasi.app.ui.music

import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.theme.Tint

private val CARD = RoundedCornerShape(10.dp)

/** Los kaartje onderaan met een klein plaatje, titel, knoppen en een voortgangslijntje. */
@Composable
fun MiniBar(
    source: PlayerSource,
    tint: Tint,
    title: String,
    subtitle: String,
    openLabel: String,
    onOpen: () -> Unit,
    buttons: @Composable RowScope.() -> Unit,
) {
    val up = rememberSwipeUp(onOpen)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(6.dp, CARD)
            .clip(CARD)
            .background(tint.base)
            .border(1.dp, tint.on.copy(alpha = 0.18f), CARD)
            .lockedSwipe(null, up)
            .clickable(onClickLabel = openLabel, onClick = onOpen),
    ) {
        Row(Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SmallCase(source, tint)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(title, color = tint.on, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotEmpty()) {
                    Text(subtitle, color = tint.on, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            buttons()
        }
        ProgressLine(source, tint)
    }
}

/** Klein schuin doosje; draait niet. */
@Composable
private fun SmallCase(source: PlayerSource, tint: Tint) {
    Box(Modifier.size(48.dp)) {
        // De rug en de schuine onderkant steken buiten het vierkant van de hoes.
        CdBox(source.cover, tint, 38.dp, shadow = false, Modifier.offset(x = 7.dp, y = 2.dp))
    }
}

/** Een dun lijntje; een paar keer per seconde bijgewerkt en alleen opnieuw getekend. */
@Composable
private fun ProgressLine(source: PlayerSource, tint: Tint) {
    val latest by rememberUpdatedState(source)
    var progress by remember { mutableFloatStateOf(0f) }
    val owner = LocalLifecycleOwner.current
    val tags = LocalContainer.current.tags.tags
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val duration = knownDuration(latest.duration, latest.cover, tags.value)
                progress = progressOf(latest.position, duration)
                delay(250)
            }
        }
    }
    Box(
        Modifier.fillMaxWidth().height(4.dp).background(tint.on.copy(alpha = 0.25f)).drawBehind {
            drawRect(tint.second, size = Size(size.width * progress, size.height))
        },
    )
}
