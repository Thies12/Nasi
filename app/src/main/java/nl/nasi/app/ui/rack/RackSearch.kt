package nl.nasi.app.ui.rack

import kotlin.math.roundToInt
import nl.nasi.app.data.library.normalize

/** De letters om uit te kiezen; # is alles wat niet met een letter begint. */
val PICK_LETTERS: List<Char> = listOf('#') + ('A'..'Z')

/** Onder welke letter iets staat; accenten horen bij hun basisletter. */
fun letterOf(name: String): Char = normalize(name).firstOrNull()?.uppercaseChar()?.takeIf { it in 'A'..'Z' } ?: '#'

/** Per letter de eerste plek; een letter zonder iets ontbreekt. */
fun firstPerLetter(letters: List<Char>): Map<Char, Int> {
    val first = HashMap<Char, Int>()
    letters.forEachIndexed { index, letter -> first.putIfAbsent(letter, index) }
    return first
}

/** Zoeken in de bak. Per plek de teksten waarin gezocht wordt; die worden een keer klaargezet. */
class RackSearch(texts: List<List<String>>) {
    // Met een spatie ervoor is "begin van een woord" gewoon zoeken naar spatie en woord.
    private val plain = texts.map { parts -> " " + normalize(parts.joinToString(" ")) }

    /** De plekken die passen: eerst waar elk woord een woord begint, daarna de rest, in volgorde van de bak. */
    fun find(query: String): List<Int> {
        val words = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val starts = ArrayList<Int>()
        val inside = ArrayList<Int>()
        plain.forEachIndexed { index, text ->
            if (words.all { it in text }) {
                if (words.all { " $it" in text }) starts.add(index) else inside.add(index)
            }
        }
        return starts + inside
    }
}

/** De plek in een rek voor doosje [index]; in een rond rek de dichtstbijzijnde vanaf [current]. */
fun nearestPlace(current: Float, index: Int, count: Int, loops: Boolean): Int =
    if (loops) index + count * ((current - index) / count).roundToInt() else index
