package nl.nasi.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import nl.nasi.app.data.nas.NasPath

/** Een kleurvlak met de leesbare tekstkleur erop en een tweede kleur voor bogen en accenten. */
@Immutable
data class Tint(val base: Color, val on: Color, val second: Color, val onSecond: Color)

/** De kleuren van de jaren 70. */
object Retro {
    val Orange = Color(0xFFDF7216)
    val Mustard = Color(0xFFC38413)
    val Terracotta = Color(0xFFA34D1E)
    val Brown = Color(0xFF935C26)
    val Avocado = Color(0xFF646627)
    val Moss = Color(0xFF5C5C1E)
    val Olive = Color(0xFF8F753A)
    val Sand = Color(0xFFC6A059)
    val Royal = Color(0xFF0D3C7E)
    val Navy = Color(0xFF143956)
    val Petrol = Color(0xFF104966)
    val Steel = Color(0xFF4C6F83)
    val Violet = Color(0xFF452862)
    val Magenta = Color(0xFF8B2E5B)
    val Fuchsia = Color(0xFFB93058)
    val Ink = Color(0xFF271F12)
    val Cream = Color(0xFFF5EFE1)

    val tints: List<Tint> = listOf(
        Tint(Orange, Ink, Petrol, Cream),
        Tint(Petrol, Cream, Orange, Ink),
        Tint(Fuchsia, Cream, Mustard, Ink),
        Tint(Mustard, Ink, Royal, Cream),
        Tint(Royal, Cream, Orange, Ink),
        Tint(Avocado, Cream, Sand, Ink),
        Tint(Violet, Cream, Fuchsia, Cream),
        Tint(Terracotta, Cream, Sand, Ink),
        Tint(Steel, Cream, Navy, Cream),
        Tint(Magenta, Cream, Orange, Ink),
    )
}

/** Zo wordt een kleur bewaard: als plek in [Retro.tints]. Null als hij daar niet in staat. */
fun tintIndex(tint: Tint): Int? = Retro.tints.indexOf(tint).takeIf { it >= 0 }

/** De bewaarde kleur terug; null bij een ongeldige waarde. */
fun tintAt(index: Int): Tint? = Retro.tints.getOrNull(index)

/** Vaste kleur per map: dezelfde map heeft overal dezelfde kleur. */
fun tintFor(path: NasPath): Tint = Retro.tints[Math.floorMod(path.toUriString().hashCode(), Retro.tints.size)]
