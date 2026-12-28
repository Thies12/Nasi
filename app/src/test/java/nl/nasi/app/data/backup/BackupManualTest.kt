package nl.nasi.app.data.backup

import androidx.work.WorkInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupManualTest {
    private val chosen = BackupSettings(enabled = true, albums = listOf(BackupAlbum("1", "Camera")))

    @Test
    fun `lopend werk is zoeken`() {
        assertEquals(ManualBackup.SEARCHING, manualState(WorkInfo.State.RUNNING, 0, true))
        assertEquals(ManualBackup.SEARCHING, manualState(WorkInfo.State.RUNNING, 2, false))
    }

    @Test
    fun `wachtend werk zonder wifi wacht op wifi`() {
        assertEquals(ManualBackup.WAITING_WIFI, manualState(WorkInfo.State.ENQUEUED, 0, false))
        assertEquals(ManualBackup.WAITING_WIFI, manualState(WorkInfo.State.BLOCKED, 1, false))
    }

    @Test
    fun `wachtend werk met wifi start of probeert opnieuw`() {
        assertEquals(ManualBackup.STARTING, manualState(WorkInfo.State.ENQUEUED, 0, true))
        assertEquals(ManualBackup.RETRY, manualState(WorkInfo.State.ENQUEUED, 1, true))
    }

    @Test
    fun `zonder of na werk is er niets`() {
        assertEquals(ManualBackup.IDLE, manualState(null, 0, false))
        assertEquals(ManualBackup.IDLE, manualState(WorkInfo.State.SUCCEEDED, 0, true))
        assertEquals(ManualBackup.IDLE, manualState(WorkInfo.State.CANCELLED, 0, true))
    }

    @Test
    fun `een fout gaat voor`() {
        val settings = chosen.copy(albums = null, lastError = "Nasi mag niet bij je foto's.")
        assertEquals("Nasi mag niet bij je foto's.", manualNotice(settings, 3))
    }

    @Test
    fun `zonder album zegt het dat`() {
        val expected = "Er is nog geen album gekozen. Kies er hieronder een."
        assertEquals(expected, manualNotice(chosen.copy(albums = null), 0))
        assertEquals(expected, manualNotice(chosen.copy(albums = emptyList()), 0))
    }

    @Test
    fun `het aantal staat in het bericht`() {
        assertEquals("Alles stond al op de NAS.", manualNotice(chosen, 0))
        assertEquals("1 foto bewaard op de NAS.", manualNotice(chosen, 1))
        assertEquals("12 foto's bewaard op de NAS.", manualNotice(chosen, 12))
    }
}
