package nl.nasi.app.ui.shell

import nl.nasi.app.playback.MusicState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import nl.nasi.app.cast.CastState
import nl.nasi.app.ui.cast.CastMini
import nl.nasi.app.ui.common.motionAllowed
import nl.nasi.app.ui.music.MiniPlayer
import nl.nasi.app.ui.open.NavIcons
import nl.nasi.app.ui.theme.Tint

private const val COLOR_MS = 400

/** De kleurovergang van de balken onderaan; zonder beweging direct. */
@Composable
fun <T> barSpec(): AnimationSpec<T> = if (motionAllowed()) tween(COLOR_MS) else snap()

/** De kleur van de speler die onderaan staat; [amount] loopt van gewoon (0) tot gekleurd (1). */
class BarPaint(val tint: Tint, val amount: Float)

@Composable
private fun barPaint(target: Tint?): BarPaint {
    // Valt de kleur weg, dan vervaagt de laatste.
    val last = remember { arrayOfNulls<Tint>(1) }
    if (target != null) last[0] = target
    val shown = last[0] ?: Tab.MUSIC.tint
    val base by animateColorAsState(shown.base, barSpec(), label = "vlak")
    val on by animateColorAsState(shown.on, barSpec(), label = "tekst")
    val second by animateColorAsState(shown.second, barSpec(), label = "accent")
    val onSecond by animateColorAsState(shown.onSecond, barSpec(), label = "op accent")
    val amount by animateFloatAsState(if (target != null) 1f else 0f, barSpec(), label = "kleuren")
    return BarPaint(Tint(base, on, second, onSecond), amount)
}

private const val CARD_MS = 200
private val CARD_MAX = 720.dp

/**
 * De minispeler als los kaartje met daaronder de onderbalk. [tint] is die van wat er speelt of laatst
 * speelde, null als er nog nooit iets speelde. [covered] is waar als de grote speler ervoor staat.
 */
@Composable
fun Footer(
    tint: Tint?,
    casting: CastState,
    music: MusicState,
    fullscreen: Boolean,
    tabs: Boolean,
    covered: Boolean,
    current: Tab,
    onSelect: (Tab) -> Unit,
    onExpand: () -> Unit,
    cardModifier: Modifier,
) {
    val paint = barPaint(tint)
    // Onthouden wat er stond, zodat het kaartje ook kan wegschuiven als de wachtrij al leeg is.
    val last = remember { arrayOfNulls<Any>(1) }
    val playing = casting.connected || music.current != null
    if (casting.connected) last[0] = casting else if (music.current != null) last[0] = music
    if (fullscreen) return
    if (tint != null && tabs && !covered) NavIcons(tint.on)
    PlayerCard(playing, last[0], paint.tint, onExpand, cardModifier)
    // Zonder onderbalk blijft alles zelf boven de veegstreep van Android.
    if (tabs) BottomBar(current, paint, onSelect)
    else Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
}

@Composable
private fun PlayerCard(visible: Boolean, shown: Any?, tint: Tint, onExpand: () -> Unit, modifier: Modifier) {
    val motion = motionAllowed()
    val size: FiniteAnimationSpec<IntSize> = if (motion) tween(CARD_MS) else snap()
    val alpha: FiniteAnimationSpec<Float> = if (motion) tween(CARD_MS) else snap()
    AnimatedVisibility(
        visible,
        enter = expandVertically(size) + fadeIn(alpha),
        exit = shrinkVertically(size) + fadeOut(alpha),
    ) {
        Box(modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp), Alignment.Center) {
            Box(Modifier.widthIn(max = CARD_MAX)) {
                when (shown) {
                    is CastState -> CastMini(shown, tint, onExpand)
                    is MusicState -> MiniPlayer(shown, tint, onExpand)
                }
            }
        }
    }
}
