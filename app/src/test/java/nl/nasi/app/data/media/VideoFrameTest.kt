package nl.nasi.app.data.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class VideoFrameTest {
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    private fun pick(lights: List<Double?>, seen: MutableList<Long> = mutableListOf()): Int? =
        firstLight(lights.indices.map { it.toLong() }, { null }, { lights[it]!! }) { time ->
            seen += time
            time.toInt().takeIf { lights[it] != null }
        }

    @Test fun measuresLight() {
        assertEquals(0.0, lightShare(IntArray(10) { black }), 0.0)
        assertEquals(0.5, lightShare(IntArray(10) { if (it < 5) black else white }), 0.0)
    }

    @Test fun keepsTheFirstMomentWhenItIsNotBlack() {
        val seen = mutableListOf<Long>()
        assertEquals(0, pick(listOf(0.4, 0.9), seen))
        assertEquals(listOf(0L), seen)
    }

    @Test fun takesALaterMomentWhenBlack() = assertEquals(2, pick(listOf(0.0, 0.05, 0.6, 0.9)))

    @Test fun takesTheLightestWhenAllAreDark() = assertEquals(1, pick(listOf(0.0, 0.05, null, 0.02)))

    @Test fun nothingWithoutFrames() = assertNull(pick(listOf(null, null)))

    @Test fun keepsNothingWhenReadingFails() {
        assertThrows(IOException::class.java) {
            firstLight(listOf(0L, 1L), { IOException() }, { 0.0 }) { it }
        }
    }

    @Test fun shortOrUnknownVideosOnlyUseTheStart() {
        assertEquals(listOf(3_000_000L), frameTimes(0))
        assertEquals(listOf(3_000_000L), frameTimes(5_000))
        assertEquals(listOf(3_000_000L, 6_000_000L, 12_000_000L, 21_000_000L, 30_000_000L), frameTimes(60_000))
    }
}
