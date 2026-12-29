package nl.nasi.app.ui.music

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import nl.nasi.app.ui.common.WIDE_HEIGHT
import nl.nasi.app.ui.common.isWide
import nl.nasi.app.ui.open.BarIcons
import nl.nasi.app.ui.open.motionOn
import nl.nasi.app.ui.theme.Tint

/**
 * De speler: kop, het doosje of de tv, en daaronder titel en bediening. Omlaag vegen sluit.
 * [artwork] krijgt de ruimte die overblijft en de veeg om te sluiten.
 */
@Composable
fun PlayerPage(
    source: PlayerSource,
    tint: Tint,
    header: @Composable () -> Unit,
    onClose: () -> Unit,
    extra: @Composable () -> Unit = {},
    onRest: (Boolean) -> Unit = {},
    artwork: @Composable (Modifier, Swipe) -> Unit,
) {
    BarIcons(tint.on)
    val dismiss = rememberDismiss(onClose)
    val rest by rememberUpdatedState(onRest)
    // Alleen melden als hij van of naar zijn plek gaat.
    LaunchedEffect(dismiss) { snapshotFlow { dismiss.offset == 0f }.collect { rest(it) } }
    var listOpen by rememberSaveable { mutableStateOf(false) }
    val top = @Composable { Box(Modifier.lockedSwipe(null, dismiss)) { header() } }
    val showList = if (source.queue.isNotEmpty()) ({ listOpen = true }) else null
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onSizeChanged { dismiss.height = it.height }
            .graphicsLayer { translationY = dismiss.offset }
            .background(tint.base)
            .safeDrawingPadding(),
    ) {
        val lying = maxWidth > maxHeight
        when {
            // Op een breed scherm staan de nummers ernaast, over de volle hoogte.
            lying && showList != null && isWide(maxWidth, maxHeight) -> Row(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1.3f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                    top()
                    artwork(Modifier.weight(1f).fillMaxWidth(), dismiss)
                    Controls(source, tint, null, extra, Modifier)
                }
                // Een los paneel met ronde hoeken.
                val panel = Modifier.weight(1f).fillMaxHeight().padding(16.dp)
                    .clip(RoundedCornerShape(24.dp)).background(queueColor(tint)).padding(vertical = 8.dp)
                QueueList(source, tint, panel)
            }
            lying && maxHeight < WIDE_HEIGHT -> Column(Modifier.fillMaxSize()) {
                top()
                Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    artwork(Modifier.weight(1f).fillMaxHeight(), dismiss)
                    Controls(source, tint, showList, extra, Modifier.weight(1f).verticalScroll(rememberScrollState()))
                }
            }
            else -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                top()
                artwork(Modifier.weight(1f).fillMaxWidth(), dismiss)
                Controls(source, tint, showList, extra, Modifier)
            }
        }
    }
    if (listOpen && source.queue.isNotEmpty()) QueueSheet(source, tint) { listOpen = false }
}

@Composable
private fun Controls(
    source: PlayerSource,
    tint: Tint,
    onList: (() -> Unit)?,
    extra: @Composable () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 12.dp)) {
        Title(source.title, tint)
        if (source.artist.isNotEmpty()) {
            Text(source.artist, color = tint.on, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        source.error?.let { ErrorText(it) }
        if (source.playable) {
            SeekBar(source, tint)
            TransportButtons(source, tint, onList)
        }
        source.tv?.let { TvRow(it, tint) }
        source.volume?.let { VolumeRow(it, tint) }
        Box(Modifier.align(Alignment.CenterHorizontally)) { extra() }
    }
}

/** Eén regel; een lange titel loopt rustig door als er bewogen mag worden. */
@Composable
private fun Title(title: String, tint: Tint) {
    val heading = Modifier.fillMaxWidth().semantics { heading() }
    val moving = motionOn()
    Text(
        title,
        if (moving) heading.basicMarquee(iterations = Int.MAX_VALUE) else heading,
        color = tint.on,
        style = MaterialTheme.typography.headlineLarge,
        maxLines = 1,
        overflow = if (moving) TextOverflow.Clip else TextOverflow.Ellipsis,
    )
}

@Composable
private fun ErrorText(text: String) {
    Text(
        text,
        Modifier.background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(8.dp)).padding(8.dp),
        color = MaterialTheme.colorScheme.onErrorContainer,
    )
}
