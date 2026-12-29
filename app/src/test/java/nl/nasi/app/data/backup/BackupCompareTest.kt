package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasException.Reason
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.EOFException

private const val VOLUME = "external_primary"

class BackupCompareTest {
    private val kept = BackupRecord(
        1, VOLUME, "camera", "a.jpg", 10, 1000, NasPath("map").child("a.jpg"), status = BackupStatus.KEEP,
    )
    private val back = PhoneItem(7, VOLUME, "b.jpg", size = 10, taken = 1000, bucketId = "camera")
    private val plan = planBackup(listOf(back), listOf(kept), setOf("camera"), true, setOf(VOLUME))

    private fun check(same: () -> Boolean) = checkLoose(plan.loose, { false }) { _, _ -> same() }

    @Test
    fun `een losse overeenkomst wordt niet zomaar verstuurd of aangenomen`() {
        assertTrue(plan.new.isEmpty())
        assertTrue(plan.updated.isEmpty())
        assertEquals(listOf(LooseMatch(back, listOf(kept))), plan.loose)
    }

    @Test
    fun `gelijke inhoud is de gehouden foto en wordt onthouden`() {
        val result = check { true }
        assertTrue(result.new.isEmpty())
        val data = BackupData(records = listOf(kept)).following(result.confirmed)
        assertEquals(kept.copy(mediaId = 7), data.records.single())
        val again = planBackup(listOf(back), data.records, setOf("camera"), true, setOf(VOLUME))
        assertTrue(again.new.isEmpty())
        assertTrue(again.loose.isEmpty())
    }

    @Test
    fun `andere inhoud is een nieuwe foto en de gehouden regel blijft`() {
        val result = check { false }
        assertEquals(listOf(back), result.new)
        assertTrue(result.confirmed.isEmpty())
    }

    @Test
    fun `is het bestand van de NAS weg dan wordt hij verstuurd`() {
        assertEquals(listOf(back), check { throw NasException(Reason.NOT_FOUND) }.new)
    }

    @Test
    fun `zonder verbinding gebeurt er deze ronde niets`() {
        for (reason in listOf(Reason.UNREACHABLE, Reason.INTERRUPTED, Reason.NO_ACCESS)) {
            val result = check { throw NasException(reason) }
            assertTrue(result.new.isEmpty())
            assertTrue(result.confirmed.isEmpty())
            assertEquals(if (reason in STOPPING) reason else null, result.stopped)
            assertEquals(if (reason in STOPPING) 0 else 1, result.failed)
        }
    }

    @Test
    fun `begin en eind van een bestand`() {
        for (size in listOf(10, 128 * 1024, 150 * 1024, 400 * 1024)) {
            val data = ByteArray(size) { (it % 251).toByte() }
            val ends = endsOf(ByteArrayInputStream(data), size.toLong())
            assertArrayEquals(data.copyOf(minOf(size, 128 * 1024)), ends.head)
            val tail = if (size > 128 * 1024) data.copyOfRange(size - 64 * 1024, size) else ByteArray(0)
            assertArrayEquals(tail, ends.tail)
        }
        assertThrows(EOFException::class.java) { endsOf(ByteArrayInputStream(ByteArray(5)), 6) }
    }
}
