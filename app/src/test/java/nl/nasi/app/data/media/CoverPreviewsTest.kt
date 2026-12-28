package nl.nasi.app.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoverPreviewsTest {
    @Test fun nearestFirstAlternatingAfterAndBefore() {
        assertEquals(listOf(2, 3, 1, 4, 0, 5), warmOrder(2, 6, loops = false).toList())
        assertEquals(listOf(0, 1, 2), warmOrder(-5, 3, loops = false).toList())
    }

    @Test fun loopsAroundWithoutDoubles() {
        assertEquals(listOf(0, 1, 5, 2, 4, 3), warmOrder(0, 6, loops = true).toList())
        assertEquals(listOf(4, 0, 3, 1, 2), warmOrder(-1, 5, loops = true).toList())
        assertEquals(2000, warmOrder(1234, 2000, loops = true).toSet().size)
        assertEquals(2000, warmOrder(1234, 2000, loops = true).count())
    }

    @Test fun emptyRackGivesNothing() {
        assertEquals(emptyList<Int>(), warmOrder(0, 0, loops = false).toList())
    }

    @Test fun dropsTheLongestUnusedAboveTheLimit() {
        val lru = SizedLru<String, Int>(max = 30) { it }
        lru.put("a", 10)
        lru.put("b", 10)
        lru.put("c", 10)
        lru["a"]
        assertEquals(listOf("b"), lru.put("d", 10))
        assertNull(lru["b"])
        assertEquals(30L, lru.size)
        lru.put("a", 5)
        assertEquals(25L, lru.size)
    }
}
