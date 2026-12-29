package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasException.Reason
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

private val SHARE = NasPath("s")
private val MONTH = SHARE.child("maand")
private val OTHER = SHARE.child("weg")

class BackupMissingTest {
    private val listed = mutableListOf<NasPath>()

    private fun record(path: NasPath, status: BackupStatus = BackupStatus.ASK) =
        BackupRecord(1, "v", "camera", path.name, 10, 1, path, status = status)

    private fun entry(path: NasPath) = NasEntry(path, false, 10, 1)

    /** Een NAS met alleen de map MONTH en daarin [files]; [broken] geeft die fout bij die map. */
    private fun missing(
        records: List<BackupRecord>,
        files: List<NasPath>,
        broken: Map<NasPath, Reason> = emptyMap(),
    ): Set<NasPath> = missingAsked(records, { folder ->
        listed += folder
        broken[folder]?.let { throw NasException(it) }
        when (folder) {
            MONTH -> files.map(::entry)
            SHARE -> emptyList()
            else -> throw NasException(Reason.NOT_FOUND)
        }
    }) { if (it !in files) throw NasException(Reason.NOT_FOUND) }

    private val there = MONTH.child("er.jpg")
    private val gone = MONTH.child("weg.jpg")
    private val elsewhere = OTHER.child("a.jpg")

    @Test fun onlyWhatIsNotThereAndEachFolderOnce() {
        val records = listOf(record(there), record(gone), record(elsewhere), record(OTHER.child("b.jpg")))
        assertEquals(setOf(gone, elsewhere, OTHER.child("b.jpg")), missing(records, listOf(there)))
        assertEquals(listOf(MONTH, OTHER, SHARE), listed)
    }

    @Test fun errorsChangeNothing() {
        for (reason in listOf(Reason.UNREACHABLE, Reason.INTERRUPTED, Reason.NO_ACCESS, Reason.SHARE_MISSING)) {
            assertThrows(NasException::class.java) {
                missing(listOf(record(gone)), emptyList(), mapOf(MONTH to reason))
            }
        }
        // De map is er niet, maar de share is niet te lezen.
        assertThrows(NasException::class.java) {
            missing(listOf(record(elsewhere)), emptyList(), mapOf(SHARE to Reason.NO_ACCESS))
        }
    }

    @Test fun otherRecordsAreNeverTouched() {
        val records = BackupStatus.entries.filter { it != BackupStatus.ASK }.map { record(gone, it) }
        assertEquals(emptySet<NasPath>(), missing(records, emptyList()))
        val data = BackupData(records = records + record(gone))
        assertEquals(records, data.dropping(setOf(gone)).records)
    }
}
