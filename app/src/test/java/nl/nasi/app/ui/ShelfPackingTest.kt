package nl.nasi.app.ui

import nl.nasi.app.ui.home.packShelves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfPackingTest {
    @Test
    fun plankenBlijvenOpVolgordeEnEenLatereMagNaarVoren() {
        val lines = packShelves(listOf(2, 2, 4, 1, 9), 5)

        assertEquals(listOf(listOf(0, 1, 3), listOf(2), listOf(4)), lines.map { line -> line.map { it.index } })
    }

    @Test
    fun allesPreciesEenKeerEnNooitTeBreed() {
        val counts = List(40) { (it * 7) % 11 }

        for (columns in 1..6) {
            val lines = packShelves(counts, columns)

            assertEquals(counts.indices.toList(), lines.flatten().map { it.index }.sorted())
            assertTrue(lines.all { line -> line.isNotEmpty() && line.sumOf { it.span } <= columns })
            assertEquals(lines.map { it.first().index }.sorted(), lines.map { it.first().index })
        }
    }

    @Test
    fun geenPlankenGeenRegels() {
        assertTrue(packShelves(emptyList(), 4).isEmpty())
    }
}
