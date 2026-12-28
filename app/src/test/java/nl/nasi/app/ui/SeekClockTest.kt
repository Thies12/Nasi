package nl.nasi.app.ui

import nl.nasi.app.ui.music.SeekClock
import org.junit.Assert.assertEquals
import org.junit.Test

class SeekClockTest {
    private val clock = SeekClock(holdMs = 1_500)

    @Test fun estimatesBetweenPollsWhilePlaying() {
        clock.poll(10_000, 60_000, playing = true, now = 0)
        assertEquals(10_300L, clock.positionAt(300))
    }

    @Test fun standsStillWhenPaused() {
        clock.poll(10_000, 60_000, playing = false, now = 0)
        assertEquals(10_000L, clock.positionAt(900))
    }

    @Test fun neverRunsPastTheEndOrFarAhead() {
        clock.poll(59_900, 60_000, playing = true, now = 0)
        assertEquals(60_000L, clock.positionAt(500))
        clock.poll(1_000, 60_000, playing = true, now = 0)
        assertEquals(3_000L, clock.positionAt(10_000))
    }

    @Test fun holdsChosenPlaceUntilPlayerArrives() {
        clock.poll(10_000, 60_000, playing = true, now = 0)
        clock.seek(40_000, now = 100)
        clock.poll(10_400, 60_000, playing = true, now = 500)
        assertEquals(40_000L, clock.positionAt(600))
        clock.poll(40_100, 60_000, playing = true, now = 700)
        assertEquals(40_200L, clock.positionAt(800))
    }

    @Test fun givesUpAfterTimeout() {
        clock.poll(10_000, 60_000, playing = false, now = 0)
        clock.seek(40_000, now = 0)
        clock.poll(10_000, 60_000, playing = false, now = 1_000)
        assertEquals(40_000L, clock.positionAt(1_000))
        clock.poll(10_000, 60_000, playing = false, now = 1_500)
        assertEquals(10_000L, clock.positionAt(1_500))
    }
}
