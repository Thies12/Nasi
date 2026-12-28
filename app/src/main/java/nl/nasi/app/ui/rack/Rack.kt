package nl.nasi.app.ui.rack

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import nl.nasi.app.ui.open.motionOn

/** Schuift het rek naar doosje [index]. */
suspend fun Animatable<Float, AnimationVector1D>.slideTo(index: Int, animate: Boolean, velocity: Float = 0f) {
    if (animate) {
        animateTo(index.toFloat(), spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow), velocity)
    } else {
        snapTo(index.toFloat())
    }
}

/** Vanaf zoveel doosjes loopt het rek rond: na het laatste komt weer het eerste. */
private const val LOOP_FROM = CASES_FRONT + CASES_BACK + 1
private const val FAR = 1_000_000

/** De plekken waar je heen kunt; bij een rond rek ook voorbij de lijst. */
internal fun places(count: Int): IntRange = if (count >= LOOP_FROM) -FAR..FAR else 0 until count

/** De schuine rij doosjes: tikken kiest, nog eens tikken opent. Slepen doet [rackSwipe]. */
@Composable
fun Rack(
    items: List<RackItem>,
    position: Animatable<Float, AnimationVector1D>,
    selected: Int,
    film: Boolean,
    modifier: Modifier = Modifier,
    big: Boolean = false,
    onOpen: (RackItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val animate = motionOn()
    val open by rememberUpdatedState(onOpen)
    val range = remember(items.size) { places(items.size) }
    fun at(place: Int) = items[place.mod(items.size)]
    val choose: (Int) -> Unit = { scope.launch { position.slideTo(it.coerceIn(range), animate) } }
    BoxWithConstraints(modifier.clipToBounds().softEdges()) {
        val geometry = with(LocalDensity.current) { RackGeometry(maxWidth.toPx(), maxHeight.toPx(), film, big) }
        val current = at(selected)
        WarmCovers(items, position, geometry)
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(items, geometry, position) {
                    detectTapGestures { point ->
                        val index = geometry.hit(point, position.value, range) ?: return@detectTapGestures
                        if (index == position.value.roundToInt()) open(at(index)) else choose(index)
                    }
                }
                .semantics {
                    val about = listOf(current.title, current.subtitle, current.detail).filter { it.isNotEmpty() }.joinToString()
                    contentDescription = "Rek: $about, ${selected.mod(items.size) + 1} van ${items.size}"
                    onClick("Openen") {
                        open(current)
                        true
                    }
                    customActions = listOf(
                        CustomAccessibilityAction("Vorige") {
                            choose(selected - 1)
                            true
                        },
                        CustomAccessibilityAction("Volgende") {
                            choose(selected + 1)
                            true
                        },
                    )
                },
        ) {
            // Verplaatsbaar: een doosje dat van groep wisselt houdt zijn plaatje.
            val cases = remember(items, geometry) { mutableMapOf<Int, @Composable () -> Unit>() }
            cases.keys.retainAll { it in selected - CASES_FRONT - 1..selected + CASES_BACK + 1 }
            for (group in blurGroups) {
                Box(Modifier.matchParentSize().groupBlur(group.radius)) {
                    for (index in selected + group.from downTo selected + group.to) {
                        if (index !in range) continue
                        key(index) {
                            cases.getOrPut(index) {
                                movableContentOf { RackCase(at(index), geometry) { index - position.value } }
                            }()
                        }
                    }
                }
            }
        }
    }
}
