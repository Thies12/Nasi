package nl.nasi.app.ui.rack

import nl.nasi.app.ui.common.isWide
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import nl.nasi.app.ui.common.LocalActions
import nl.nasi.app.ui.common.LocalContainer
import nl.nasi.app.ui.home.HomeKind
import nl.nasi.app.ui.shell.Routes

/** De bak met cd's of videobanden; de gekozen plek wordt per soort en share onthouden. */
@Composable
fun RackView(kind: HomeKind, share: String, items: List<RackItem>, modifier: Modifier = Modifier) {
    val places = rememberSaveableStateHolder()
    places.SaveableStateProvider("$kind-$share") { RackContent(kind, items, modifier) }
}

@Composable
private fun RackContent(kind: HomeKind, items: List<RackItem>, modifier: Modifier) {
    val actions = LocalActions.current
    val container = LocalContainer.current
    // De sleutel en niet het nummer, zodat de plek blijft als er iets bij komt.
    var saved by rememberSaveable { mutableStateOf<String?>(null) }
    val position = remember(items) { Animatable(items.indexOfFirst { it.key == saved }.coerceAtLeast(0).toFloat()) }
    val selected by remember(position) { derivedStateOf { position.value.roundToInt() } }
    val item = items[selected.mod(items.size)]
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(item.key) {
        if (saved != null && saved != item.key) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        saved = item.key
    }
    val open: (RackItem) -> Unit = { chosen ->
        // Een losse film: de carrousel begint bij die film.
        val start = chosen.files.firstOrNull()?.path?.takeIf { chosen.key.startsWith("film:") }
        actions.openPage(Routes.carousel(chosen.folder, kind, start))
    }
    val playFrom = { index: Int ->
        if (kind == HomeKind.MUSIC) actions.playMusic(item.files, index)
        else actions.open(item.files[index], item.files)
    }
    val play = {
        if (kind == HomeKind.MUSIC) {
            actions.playMusic(item.files)
        } else {
            startOf(item, container.progressStore.state.value)?.let { actions.open(it, item.files) }
        }
        Unit
    }
    val swipe = Modifier.rackSwipe(position, items.size)
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (isWide(maxWidth, maxHeight)) {
            val bin = @Composable { place: Modifier ->
                Bin(kind, items, position, selected, true, place.then(swipe).systemGestureExclusion(), open)
            }
            val side = @Composable { place: Modifier ->
                RackSide(item, kind == HomeKind.FILM, swipe, place.padding(12.dp), { open(item) }, play, playFrom)
            }
            // Liggend naast elkaar, staand onder elkaar.
            if (maxWidth > maxHeight) {
                Row(Modifier.fillMaxSize()) {
                    bin(Modifier.weight(0.62f).fillMaxHeight())
                    side(Modifier.weight(0.38f).fillMaxHeight())
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    bin(Modifier.weight(0.55f).fillMaxWidth())
                    side(Modifier.weight(0.45f).fillMaxWidth())
                }
            }
        } else {
            val compact = maxHeight < 440.dp
            Column(Modifier.fillMaxSize().then(swipe).systemGestureExclusion()) {
                Bin(kind, items, position, selected, false, Modifier.weight(1f).fillMaxWidth(), open)
                RackInfo(item, compact, onOpen = { open(item) }, onPlay = play)
            }
        }
    }
}

/** Het rek met de letterknop erop. */
@Composable
private fun Bin(
    kind: HomeKind,
    items: List<RackItem>,
    position: Animatable<Float, AnimationVector1D>,
    selected: Int,
    big: Boolean,
    modifier: Modifier,
    onOpen: (RackItem) -> Unit,
) {
    Box(modifier) {
        Rack(items, position, selected, kind == HomeKind.FILM, Modifier.fillMaxSize(), big, onOpen)
        LetterJump(items, position, kind == HomeKind.FILM, big, Modifier.align(Alignment.TopStart).padding(start = 12.dp))
    }
}
