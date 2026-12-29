package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

private const val NAS = "nas-een"

class BackupStoresTest {
    @get:Rule val folder = TemporaryFolder()

    private val home = NasAccount("thuis", user = "test", password = "x", personalShare = "map")
    private val away = home.copy(host = "onderweg")

    private fun record(name: String, status: BackupStatus) =
        BackupRecord(1, "v", "camera", name, 10, 1000, NasPath("map").child(name), status = status)

    private fun trashed(name: String) = record(name, BackupStatus.TRASHED).copy(
        nasPath = NasPath("map").child("bak").child(name),
        originalPath = NasPath("map").child(name),
    )

    private fun BackupStores.put(account: NasAccount, vararg records: BackupRecord) =
        records.forEach { get(account).add(it) }

    private fun BackupStores.statuses(account: NasAccount) =
        get(account).data.value.records.associate { it.nasPath.path to it.status }

    private fun files() = folder.root.list()!!.toList()

    @Test
    fun `twee adressen worden een lijst en KEEP wint`() {
        val stores = BackupStores(folder.root)
        stores.put(home, record("a", BackupStatus.KEEP), record("b", BackupStatus.ON_PHONE), record("c", BackupStatus.ASK))
        stores.get(home).settings { it.copy(hour = 20) }
        Thread.sleep(5)
        stores.put(away, record("a", BackupStatus.ASK), record("b", BackupStatus.KEEP), trashed("d"))
        stores.get(away).settings { it.copy(hour = 22) }
        val held = stores.get(home)

        stores.identify(home, NAS) { true }
        stores.identify(away, NAS) { true }

        val expected = mapOf(
            "a" to BackupStatus.KEEP, "b" to BackupStatus.KEEP, "c" to BackupStatus.ASK, "bak/d" to BackupStatus.TRASHED,
        )
        assertEquals(expected, stores.statuses(home))
        assertEquals(expected, stores.statuses(away))
        assertEquals(22, stores.get(home).data.value.settings.hour)
        assertEquals(2, files().count { ".bewaard-" in it })
        // Na opnieuw opstarten, zonder verbinding.
        assertEquals(expected, BackupStores(folder.root).statuses(home))
        // Wie de oude lijst nog vasthield schrijft in de nieuwe.
        held.add(record("e", BackupStatus.ON_PHONE))
        assertEquals(BackupStatus.ON_PHONE, stores.statuses(away)["e"])
        assertEquals(2, files().count { ".bewaard-" in it })
    }

    @Test
    fun `de prullenbak geldt alleen als het bestand daar staat`() {
        fun merged(there: Set<String>): Set<String> {
            val a = BackupData(records = listOf(record("a", BackupStatus.ON_PHONE)), usedAt = 2)
            val b = BackupData(records = listOf(trashed("a")), usedAt = 1)
            return mergeBackups(a, b) { it.nasPath.path in there }.records.mapTo(HashSet()) { it.nasPath.path }
        }
        assertEquals(setOf("bak/a"), merged(setOf("bak/a")))
        assertEquals(setOf("a"), merged(setOf("a")))
        // Opnieuw bewaard na het weggooien: twee echte bestanden.
        assertEquals(setOf("a", "bak/a"), merged(setOf("a", "bak/a")))
    }

    @Test
    fun `lukt het kijken op de NAS niet dan verandert er niets`() {
        val stores = BackupStores(folder.root)
        stores.put(home, record("a", BackupStatus.ON_PHONE))
        stores.identify(home, NAS) { true }
        stores.put(away, trashed("a"))
        assertThrows(IOException::class.java) { stores.identify(away, NAS) { throw IOException() } }
        assertEquals(mapOf("bak/a" to BackupStatus.TRASHED), stores.statuses(away))
        assertEquals(mapOf("a" to BackupStatus.ON_PHONE), stores.statuses(home))
    }

    @Test
    fun `een andere NAS met dezelfde gebruiker heeft een eigen lijst`() {
        val stores = BackupStores(folder.root)
        stores.put(home, record("a", BackupStatus.ON_PHONE))
        stores.identify(home, NAS) { true }
        stores.identify(away, "nas-twee") { true }
        assertTrue(stores.statuses(away).isEmpty())
        // Op het adres van thuis staat nu een andere NAS.
        stores.identify(home, "nas-twee") { true }
        assertTrue(stores.statuses(home).isEmpty())
        stores.identify(home, NAS) { true }
        assertEquals(setOf("a"), stores.statuses(home).keys)
    }

    @Test
    fun `zonder identiteit blijft het per adres`() {
        val stores = BackupStores(folder.root)
        stores.put(home, record("a", BackupStatus.ON_PHONE))
        stores.identify(home, null) { true }
        assertTrue(stores.statuses(away).isEmpty())
        assertEquals(setOf("a"), stores.statuses(home).keys)
        assertTrue(folder.root.resolve(backupFileName(home)).exists())
    }

    @Test
    fun `een beschadigd bestand blijft bewaard en geeft een melding`() {
        val file = folder.root.resolve(backupFileName(home))
        file.writeText("{ kapot")
        val stores = BackupStores(folder.root)
        assertEquals(DAMAGED_WARNING, stores.get(home).data.value.warning)
        val aside = folder.root.listFiles()!!.single { ".kapot-" in it.name }
        assertEquals("{ kapot", aside.readText())
        // De melding overleeft een herstart en het samenvoegen.
        assertNotNull(BackupStores(folder.root).get(home).data.value.warning)
        stores.identify(home, NAS) { true }
        assertNotNull(stores.get(home).data.value.warning)
        assertNull(stores.get(away.copy(user = "ander")).data.value.warning)
    }
}
