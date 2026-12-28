package nl.nasi.app.ui

import nl.nasi.app.ui.rack.RackSearch
import nl.nasi.app.ui.rack.firstPerLetter
import nl.nasi.app.ui.rack.letterOf
import nl.nasi.app.ui.rack.nearestPlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RackSearchTest {
    @Test fun accentsBelongToTheirLetterAndTheRestToHash() {
        assertEquals('E', letterOf("Élan"))
        assertEquals('A', letterOf("abel"))
        assertEquals('#', letterOf("10 Stenen"))
        assertEquals('#', letterOf(""))
    }

    @Test fun firstPlacePerLetterAndMissingLetters() {
        val first = firstPerLetter(listOf("9 Levens", "Amber", "Anker", "Boot").map(::letterOf))
        assertEquals(0, first['#'])
        assertEquals(1, first['A'])
        assertEquals(3, first['B'])
        assertNull(first['C'])
    }

    private val search = RackSearch(
        listOf(listOf("Overzee", "Jan", "1 nummer"), listOf("Zeelicht", "Piet"), listOf("Café Noord", "Zoë"), listOf("Berg", "Kim")),
    )

    @Test fun startOfAWordComesFirst() {
        assertEquals(listOf(1, 0), search.find("zee"))
    }

    @Test fun ignoresCaseAndAccentsAndSearchesEveryField() {
        assertEquals(listOf(2), search.find("CAFE zoe"))
        assertEquals(listOf(3), search.find("kim"))
    }

    @Test fun nothingForEmptyOrUnknown() {
        assertEquals(emptyList<Int>(), search.find("  "))
        assertEquals(emptyList<Int>(), search.find("xyz"))
    }

    @Test fun goesTheShortWayRoundInALoopingRack() {
        assertEquals(-1, nearestPlace(current = 1f, index = 19, count = 20, loops = true))
        assertEquals(41, nearestPlace(current = 39f, index = 1, count = 20, loops = true))
        assertEquals(9, nearestPlace(current = 0f, index = 9, count = 10, loops = false))
    }
}
