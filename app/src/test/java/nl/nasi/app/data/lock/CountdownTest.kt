package nl.nasi.app.data.lock

import org.junit.Assert.assertEquals
import org.junit.Test

class CountdownTest {
    @Test
    fun `minuten en seconden`() {
        assertEquals("0:28", countdownText(28_000))
        assertEquals("15:00", countdownText(15 * 60_000L))
        assertEquals("1:05", countdownText(65_000))
    }

    @Test
    fun `een begonnen seconde telt mee`() {
        assertEquals("0:28", countdownText(27_001))
        assertEquals("0:01", countdownText(1))
        assertEquals("0:00", countdownText(0))
    }
}
