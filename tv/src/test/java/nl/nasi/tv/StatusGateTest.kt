package nl.nasi.tv

import nl.nasi.link.LinkMessage.Status
import nl.nasi.tv.logic.StatusGate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusGateTest {
    private var time = 0L
    private val gate = StatusGate { time }
    private val playing = Status(playing = true, positionMs = 1_000, durationMs = 60_000, loadId = 1)

    @Test
    fun oncePerSecondWhilePlaying() {
        assertTrue(gate.offer(playing))
        time = 500
        assertFalse(gate.offer(playing.copy(positionMs = 1_500)))
        time = 1_000
        assertTrue(gate.offer(playing.copy(positionMs = 2_000)))
    }

    @Test
    fun changesAndJumpsGoAtOnce() {
        gate.offer(playing)
        time = 100
        assertTrue(gate.offer(playing.copy(positionMs = 30_000)))
        time = 200
        assertTrue(gate.offer(playing.copy(positionMs = 30_100, playing = false)))
        time = 9_000
        assertFalse(gate.offer(playing.copy(positionMs = 30_100, playing = false)))
        gate.reset()
        assertTrue(gate.offer(playing.copy(positionMs = 30_100, playing = false)))
    }
}
