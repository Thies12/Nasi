package nl.nasi.app.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 60L * 60 * 1000

class BackupScheduleTest {
    @Test
    fun `een avondronde eindigt nooit zonder vervolg`() {
        for (result in RunResult.entries) {
            for (attempts in 0..10) {
                assertNotEquals(AfterRound.NOTHING, afterRound(result, attempts, nightly = true, stopped = false))
            }
        }
    }

    @Test
    fun `opnieuw proberen en daarna de volgende avond`() {
        assertEquals(AfterRound.RETRY, afterRound(RunResult.LATER, 4, nightly = true, stopped = false))
        assertEquals(AfterRound.PLAN_NEXT, afterRound(RunResult.LATER, 5, nightly = true, stopped = false))
        assertEquals(AfterRound.NOTHING, afterRound(RunResult.DONE, 0, nightly = false, stopped = false))
        assertEquals(AfterRound.NOTHING, afterRound(RunResult.DONE, 0, nightly = true, stopped = true))
    }

    @Test
    fun `alleen een ronde die door de klok te ver staat wordt opnieuw gepland`() {
        assertFalse(isTooFar(25 * HOUR, 0))
        assertTrue(isTooFar(27 * HOUR, 0))
        assertFalse(isTooFar(-HOUR, 0))
        assertFalse(isTooFar(Long.MAX_VALUE, 0))
    }
}
