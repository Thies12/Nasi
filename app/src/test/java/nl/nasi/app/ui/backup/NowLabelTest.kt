package nl.nasi.app.ui.backup

import nl.nasi.app.data.backup.BackupProgress
import nl.nasi.app.data.backup.ManualBackup
import org.junit.Assert.assertEquals
import org.junit.Test

class NowLabelTest {
    @Test
    fun `uit of op slot kan niet`() {
        val off = NowLabel("Nu back-uppen", false)
        assertEquals(off, nowLabel(false, false, null, ManualBackup.IDLE))
        assertEquals(off, nowLabel(true, true, BackupProgress(0, 2), ManualBackup.SEARCHING))
    }

    @Test
    fun `voortgang telt vanaf een`() {
        val label = nowLabel(true, false, BackupProgress(0, 5), ManualBackup.SEARCHING)
        assertEquals(NowLabel("Bezig: 1 van 5", false), label)
    }

    @Test
    fun `elke stand heeft een eigen tekst`() {
        fun label(manual: ManualBackup) = nowLabel(true, false, null, manual)
        assertEquals(NowLabel("Foto's zoeken…", false), label(ManualBackup.SEARCHING))
        assertEquals(NowLabel("Starten…", true), label(ManualBackup.STARTING))
        assertEquals(NowLabel("Wacht op wifi", true), label(ManualBackup.WAITING_WIFI))
        assertEquals(NowLabel("Opnieuw proberen", true), label(ManualBackup.RETRY))
        assertEquals(NowLabel("Nu back-uppen", true), label(ManualBackup.IDLE))
    }
}
