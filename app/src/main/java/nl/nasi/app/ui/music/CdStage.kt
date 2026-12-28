package nl.nasi.app.ui.music

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.open.motionOn
import nl.nasi.app.ui.rack.SKEW
import nl.nasi.app.ui.rack.silverDisc
import nl.nasi.app.ui.rack.skewed
import nl.nasi.app.ui.theme.Tint

/** Eén ronde in ongeveer 5 seconden. */
private const val DEGREES_PER_SECOND = 72f
private const val SLIDE_MS = 500
private const val SETTLE_MS = 220
private const val WAIT_MS = 1_500L
private const val WAIT_TV_MS = 4_000L

/** Maten als deel van de voorkant van het doosje. */
private const val DISC = 0.93f
private const val DISC_LEFT = 0.06f
private const val OUT = 0.4f
private const val WHOLE_WIDTH = CD_SPINE + DISC_LEFT + DISC + OUT
private const val ABOVE = CD_SPINE * (0.5f + SKEW)
private const val WHOLE_HEIGHT = 1f + SKEW + ABOVE

/** De nummers in beeld, als plek in de wachtrij. */
private class Shown(val center: Int, val previous: Int?, val next: Int?)

/** Vegen over het doosje: meebewegen, wisselen of terugveren. */
private class CaseSwipe(
    private val scope: CoroutineScope,
    private val fling: Float,
    private val source: () -> PlayerSource,
    private val motion: Boolean,
) : Swipe {
    var offset by mutableFloatStateOf(0f)
        private set
    var width = 1f

    /** Wat in beeld blijft zolang de speler het wisselen nog niet gemeld heeft. */
    private var held by mutableStateOf<Shown?>(null)
    private var raw = 0f
    private var settling = false
    private var waiting: Job? = null

    fun shown(): Shown = held ?: source().let { Shown(it.index, it.previousIndex, it.nextIndex) }

    private fun neighbour(step: Int): Int? = shown().let { if (step > 0) it.next else it.previous }

    /** Na het wisselen: het vorige nummer is bekend, de andere buur alleen zonder shuffle. */
    private fun arrived(from: Int, target: Int, step: Int): Shown {
        val now = source()
        val beyond = (target + step).takeIf { now.modes?.shuffle != true && it in now.queue.indices }
        return if (step > 0) Shown(target, from, beyond) else Shown(target, beyond, from)
    }

    override fun move(delta: Float) {
        if (settling) return
        raw += delta
        val there = neighbour(if (raw < 0) 1 else -1)
        // Aan het eind van de wachtrij geeft het tegendruk.
        offset = if (there == null) raw * 0.2f else raw
    }

    override fun release(velocity: Float) {
        if (settling) return
        raw = 0f
        val step = if (offset < 0) 1 else -1
        val target = neighbour(step)
        val flung = abs(velocity) > fling && sign(velocity) == sign(offset)
        if (target != null && (abs(offset) > width * 0.3f || flung)) change(step, target) else settle(0f) {}
    }

    private fun change(step: Int, target: Int) {
        waiting?.cancel()
        val from = shown()
        held = from
        // Vorige moet echt het vorige nummer zijn, niet dit nummer opnieuw.
        if (step > 0) source().next() else source().playAt(target)
        settle(-step * width) {
            held = arrived(from.center, target, step)
            offset = 0f
            waiting = scope.launch {
                val wait = if (source().tv != null) WAIT_TV_MS else WAIT_MS
                withTimeoutOrNull(wait) { snapshotFlow { source().index }.first { it == target } }
                held = null
            }
        }
    }

    private fun settle(to: Float, after: () -> Unit) {
        settling = true
        scope.launch {
            if (motion) animate(offset, to, animationSpec = tween(SETTLE_MS, easing = FastOutSlowInEasing)) { value, _ -> offset = value }
            else offset = to
            after()
            settling = false
        }
    }
}

/** Een plek in beeld: -1 links, 0 midden, 1 rechts. */
private class Slot(val id: String, val song: NasEntry?, val place: Int)

private fun slots(source: PlayerSource, swipe: CaseSwipe): List<Slot> {
    val shown = swipe.shown()
    val used = mutableSetOf<Int>()
    return listOf(shown.center to 0, shown.previous to -1, shown.next to 1).mapNotNull { (index, place) ->
        if (index == null) return@mapNotNull null
        val song = source.queue.getOrNull(index) ?: source.cover.takeIf { place == 0 }
        // In een heel korte lijst kan hetzelfde nummer twee keer in beeld zijn.
        val id = if (used.add(index)) "$index" else "$index-$place"
        Slot(id, song, place)
    }
}

/** Het cd-doosje van het nummer dat speelt; de schijf komt eruit en draait. */
@Composable
fun CdStage(source: PlayerSource, tint: Tint, down: Swipe, modifier: Modifier = Modifier) {
    val latest by rememberUpdatedState(source)
    val scope = rememberCoroutineScope()
    val motion = motionOn()
    val fling = with(LocalDensity.current) { FLING.toPx() }
    val swipe = remember { CaseSwipe(scope, fling, { latest }, motion) }
    val angle = spinning(source.wantsPlay && motion)
    BoxWithConstraints(
        modifier
            .lockedSwipe(swipe, down)
            .clipToBounds()
            .semantics {
                contentDescription = "Cd-doosje. Veeg voor vorige of volgende."
                customActions = listOf(
                    CustomAccessibilityAction("Vorige") {
                        latest.previousIndex?.let(latest::playAt)
                        true
                    },
                    CustomAccessibilityAction("Volgende") {
                        latest.next()
                        true
                    },
                )
            },
    ) {
        val side = minOf((maxWidth - 32.dp) / WHOLE_WIDTH, (maxHeight - 24.dp) / WHOLE_HEIGHT).coerceAtLeast(40.dp)
        val left = (maxWidth - side * WHOLE_WIDTH) / 2 + side * CD_SPINE
        val top = (maxHeight - side * WHOLE_HEIGHT) / 2 + side * ABOVE
        swipe.width = with(LocalDensity.current) { maxWidth.toPx() }
        slots(source, swipe).forEach { slot ->
            key(slot.id) {
                val middle = slot.place == 0
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        translationX = slot.place * size.width + swipe.offset
                        alpha = if (!middle && swipe.offset == 0f) 0f else 1f
                    },
                ) {
                    Box(Modifier.offset(left, top)) {
                        Disc(tint, side, middle && source.wantsPlay, angle.takeIf { middle })
                        CdBox(slot.song, tint, side, shadow = true)
                    }
                }
            }
        }
    }
}

/** De hoek van de schijf; loopt alleen op als [on]. */
@Composable
private fun spinning(on: Boolean): State<Float> {
    val angle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(on) {
        if (!on) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                angle.floatValue = (angle.floatValue + (now - last) / 1e9f * DEGREES_PER_SECOND) % 360f
                last = now
            }
        }
    }
    return angle
}

/** De schijf achter het doosje, schuin mee; [out] schuift hem eruit. */
@Composable
private fun Disc(tint: Tint, side: Dp, out: Boolean, angle: State<Float>?) {
    val spec = if (motionOn()) tween<Float>(SLIDE_MS, easing = LinearOutSlowInEasing) else snap()
    val slide = animateFloatAsState(if (out) 1f else 0f, spec, label = "schijf")
    Box(Modifier.size(side).drawWithContent { skewed { drawContent() } }) {
        Canvas(
            Modifier
                .offset(side * DISC_LEFT, side * (1f - DISC) / 2)
                .size(side * DISC)
                .graphicsLayer {
                    translationX = slide.value * side.toPx() * OUT
                    rotationZ = angle?.value ?: 0f
                },
        ) {
            silverDisc(center, size.minDimension / 2, tint.base)
        }
    }
}
