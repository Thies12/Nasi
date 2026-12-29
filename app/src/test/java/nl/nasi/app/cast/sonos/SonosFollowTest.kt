package nl.nasi.app.cast.sonos

import org.junit.Assert.assertEquals
import org.junit.Test

class SonosFollowTest {
    private val ours = setOf("een", "twee", "drie")
    private val watch = SonosWatch("twee", "drie", since = 0)

    private fun see(uri: String, state: String = "PLAYING", at: Long = 0, position: Long = 0, health: String = "OK") =
        watch.see(SonosStatus(uri, state, health, position, 100_000), ours, at)

    @Test fun theNextTrackMeansItMovedOn() {
        assertEquals(Follow.STAY, see("twee"))
        assertEquals(Follow.ADVANCED, see("drie"))
    }

    @Test fun anotherAppTakingOverIsNoticed() {
        assertEquals(Follow.TAKEN, see("x-file-cifs://elders/lied.mp3"))
        assertEquals(Follow.GROUPED, see("x-rincon:RINCON_2"))
    }

    @Test fun anOlderTrackOfOursIsNoTakeover() = assertEquals(Follow.STAY, see("een"))

    @Test fun anEmptySpeakerCountsOnlyAfterAWhile() {
        assertEquals(Follow.STAY, see(""))
        assertEquals(Follow.STAY, see(""))
        assertEquals(Follow.TAKEN, see(""))
    }

    @Test fun theEndIsOnlyTheEndNearTheEnd() {
        see("twee", position = 98_000)
        assertEquals(Follow.ENDED, see("twee", "STOPPED"))
    }

    @Test fun stoppedHalfwayBySomeoneStays() {
        see("twee", position = 30_000)
        assertEquals(Follow.STAY, see("twee", "STOPPED", at = 60_000))
    }

    @Test fun neverStartingOrAnErrorIsARefusal() {
        assertEquals(Follow.STAY, see("twee", "STOPPED", at = 1_000))
        assertEquals(Follow.REFUSED, see("twee", "STOPPED", at = 9_000))
        assertEquals(Follow.REFUSED, see("twee", "STOPPED", health = "ERROR_OCCURRED"))
    }
}
