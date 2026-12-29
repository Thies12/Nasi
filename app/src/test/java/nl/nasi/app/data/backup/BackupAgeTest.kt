package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val HOUR = 60L * 60 * 1000
private const val DAY = 24 * HOUR
private const val START = 1_000 * DAY

class BackupAgeTest {
    private val fresh = BackupRecord(
        1, "v", "camera", "a.jpg", 10, 1000, NasPath("map").child("a.jpg"),
        status = BackupStatus.TRASHED, trashedAt = START, checkedAt = START,
    )

    /** Elke avond gekeken, [days] dagen lang. */
    private fun after(days: Int) = (1..days).fold(fresh) { record, day -> ticked(record, START + day * DAY) }

    @Test
    fun `precies na 30 dagen en niet eerder`() {
        val record = after(29)
        assertFalse(isExpired(record, START + 30 * DAY - 1))
        assertTrue(isExpired(record, START + 30 * DAY))
        assertEquals(1, daysLeft(record, START + 29 * DAY))
        assertEquals(0, daysLeft(record, START + 30 * DAY))
    }

    @Test
    fun `een klok die vooruit springt gooit niets te vroeg weg`() {
        val jumped = ticked(fresh, START + 400 * DAY)
        assertFalse(isExpired(jumped, START + 400 * DAY))
        assertEquals(28, daysLeft(jumped, START + 400 * DAY))
    }

    @Test
    fun `een klok die terug springt telt niet terug`() {
        val record = ticked(after(10), START - 100 * DAY)
        assertEquals(10 * DAY, record.waited)
        assertEquals(30, daysLeft(record, START - 100 * DAY))
    }

    @Test
    fun `een verkeerde klok bij het weggooien wist niet meteen`() {
        val wrong = fresh.copy(trashedAt = 0, checkedAt = 0)
        assertFalse(isExpired(ticked(wrong, START), START))
    }
}
