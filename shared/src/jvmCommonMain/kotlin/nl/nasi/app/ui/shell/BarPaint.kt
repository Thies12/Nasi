package nl.nasi.app.ui.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import nl.nasi.app.ui.common.motionAllowed
import nl.nasi.app.ui.theme.Tint

private const val COLOR_MS = 400

/** De kleurovergang van de balken onderaan; zonder beweging direct. */
@Composable
fun <T> barSpec(): AnimationSpec<T> = if (motionAllowed()) tween(COLOR_MS) else snap()

/** De kleur van de speler die onderaan staat; [amount] loopt van gewoon (0) tot gekleurd (1). */
class BarPaint(val tint: Tint, val amount: Float)

@Composable
fun barPaint(target: Tint?): BarPaint {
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
