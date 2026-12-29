package nl.nasi.app.data.backup

import nl.nasi.app.data.media.cacheKey
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.TestNas
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.util.UUID

/** Draait tegen de testserver; wordt overgeslagen als die er niet is. */
class BackupNasTest {
    @get:Rule val folder = TemporaryFolder()

    private val workName = "zz-test-" + UUID.randomUUID().toString().take(8)
    private val clients = mutableListOf<NasClient>()
    private var running = false

    private fun client() = NasClient(TestNas.account()).also { clients += it }

    @Before fun setUp() {
        TestNas.assumeRunning()
        running = true
    }

    @After fun tearDown() {
        clients.forEach { it.close() }
        if (running) TestNas.shell("find /data/persoon1 -depth -name '$workName' -exec rm -rf {} +")
    }

    private fun NasClient.put(name: String): NasPath {
        val target = createFolderIfNew()
        val data = ByteArray(1234) { it.toByte() }
        return upload(target, name, ByteArrayInputStream(data), data.size.toLong(), modified = 1_600_000_000_123)
    }

    private fun NasClient.createFolderIfNew(): NasPath =
        account.personalRoot.child(workName).also { createFolders(it) }

    @Test fun theNasKeepsItsIdentity() {
        val first = client().serverId()
        assertNotNull(first)
        assertEquals(first, client().serverId())
        TestNas.restart()
        assertEquals(first, client().serverId())
    }

    @Test fun uploadedFileHasTheSameCacheKeyAsInTheListing() {
        val nas = client()
        val path = nas.put("a.jpg")
        val listed = nas.list(path.parent!!).single { it.path == path }
        assertEquals(cacheKey("persoon1", listed), cacheKey("persoon1", nas.stat(path)))
    }

    @Test fun onlyAskedPhotosThatAreGoneAreDropped() {
        val nas = client()
        val store = BackupStore(folder.root.resolve("lijst.json"))
        val there = nas.put("er.jpg")
        val hidden = nas.put(".verborgen.jpg")
        val gone = there.parent!!.child("weg.jpg")
        val goneFolder = there.parent!!.child("geen map").child("weg.jpg")
        listOf(there, hidden, gone, goneFolder).forEachIndexed { index, path ->
            store.add(BackupRecord(1, "v", "camera", "$index.jpg", 1234, index.toLong(), path, status = BackupStatus.ASK))
        }
        BackupTrash().dropMissing(nas, store)
        assertEquals(listOf(there, hidden), store.data.value.records.map { it.nasPath })
    }

    @Test fun trashKeepsKeepAndDeletesOnlyAfterThirtyDays() {
        val nas = client()
        val store = BackupStore(folder.root.resolve("lijst.json"))
        fun record(name: String, status: BackupStatus) =
            BackupRecord(1, "v", "camera", name, 1234, name.hashCode().toLong(), nas.put(name), status = status)
        val kept = record("houden.jpg", BackupStatus.KEEP)
        val gone = record("weg.jpg", BackupStatus.ASK)
        store.add(kept)
        store.add(gone)
        val trash = BackupTrash()

        // Het scherm geeft een oude regel van de gehouden foto mee: die blijft toch staan.
        trash.moveToTrash(nas, store, listOf(kept.copy(status = BackupStatus.ASK), gone))
        nas.stat(kept.nasPath)
        val binned = store.data.value.withStatus(BackupStatus.TRASHED).single()
        nas.stat(binned.nasPath)

        // De klok een jaar vooruit: nog niet weg.
        val jump = binned.trashedAt + 365L * 24 * 60 * 60 * 1000
        trash.cleanUp(nas, store, jump)
        nas.stat(binned.nasPath)

        // Dertig avonden verder wel, en de gehouden foto niet.
        val day = 24L * 60 * 60 * 1000
        for (night in 1..30) trash.cleanUp(nas, store, jump + night * day)
        assertThrows(NasException::class.java) { nas.stat(binned.nasPath) }
        nas.stat(kept.nasPath)
        assertEquals(listOf(BackupStatus.KEEP), store.data.value.records.map { it.status })
    }
}
