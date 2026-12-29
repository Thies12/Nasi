package nl.nasi.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Contrast voor tekst en voor lijntjes, volgens de gewone richtlijn. */
const val TEXT_CONTRAST = 4.5f
const val LINE_CONTRAST = 3f

private const val DIMMED = 0.7f
private const val STEPS = 10

fun contrast(one: Color, other: Color): Float {
    val a = one.luminance() + 0.05f
    val b = other.luminance() + 0.05f
    return if (a > b) a / b else b / a
}

/** [color] gedempt tot ongeveer 70%, maar niet zo ver dat het slecht leesbaar wordt op [background]. */
fun dimmed(color: Color, background: Color): Color {
    for (step in 0..STEPS) {
        val soft = color.copy(alpha = DIMMED + (1f - DIMMED) * step / STEPS)
        if (contrast(soft.compositeOver(background), background) >= TEXT_CONTRAST) return soft
    }
    return color
}

/** [accent], zo nodig een stuk richting de tekstkleur [text] tot het genoeg afsteekt tegen [background]. */
fun readable(accent: Color, background: Color, text: Color, least: Float): Color {
    for (step in 0..STEPS) {
        val mixed = lerp(accent, text, step.toFloat() / STEPS)
        if (contrast(mixed, background) >= least) return mixed
    }
    return text
}
