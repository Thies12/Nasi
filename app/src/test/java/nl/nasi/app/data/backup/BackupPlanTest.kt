package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val VOLUME = "external_primary"

class BackupPlanTest {
    private fun item(id: Long, name: String = "foto$id.jpg", album: String = "camera") =
        PhoneItem(id, VOLUME, name, size = 100 + id, taken = 1000 + id, bucketId = album)

    private fun record(item: PhoneItem, status: BackupStatus = BackupStatus.ON_PHONE) = BackupRecord(
        item.mediaId, item.volume, item.bucketId, item.name, item.size, item.taken,
        NasPath("map").child(item.name), status = status,
    )

    private fun plan(
        items: List<PhoneItem>,
        records: List<BackupRecord>,
        fullAccess: Boolean = true,
        albums: Set<String> = setOf("camera"),
        volumes: Set<String> = setOf(VOLUME),
    ) = planBackup(items, records, albums, fullAccess, volumes)

    @Test
    fun `nieuw is wat in een gekozen album staat en nog niet bewaard is`() {
        val result = plan(listOf(item(1), item(2), item(3, album = "app")), listOf(record(item(1))))
        assertEquals(listOf(item(2)), result.new)
        assertTrue(result.gone.isEmpty())
    }

    @Test
    fun `verwijderd van de telefoon wordt gevraagd`() {
        val result = plan(listOf(item(1)), listOf(record(item(1)), record(item(2))))
        assertEquals(listOf(record(item(2))), result.gone)
    }

    @Test
    fun `verplaatst naar een ander album of nummer is niet verwijderd`() {
        val moved = item(1).copy(mediaId = 9, bucketId = "andere")
        val result = plan(listOf(moved), listOf(record(item(1))))
        assertTrue(result.gone.isEmpty())
        assertTrue(result.new.isEmpty())
        assertEquals(9L, result.updated.single().second.mediaId)
        assertEquals("andere", result.updated.single().second.bucketId)
    }

    @Test
    fun `zonder volledige toegang is niets verwijderd`() {
        assertTrue(plan(emptyList(), listOf(record(item(1))), fullAccess = false).gone.isEmpty())
    }

    @Test
    fun `een uitgezet album vraagt niets`() {
        assertTrue(plan(emptyList(), listOf(record(item(1))), albums = setOf("andere")).gone.isEmpty())
    }

    @Test
    fun `een ontbrekende opslagplek vraagt niets`() {
        assertTrue(plan(emptyList(), listOf(record(item(1))), volumes = emptySet()).gone.isEmpty())
    }

    @Test
    fun `houden en prullenbak worden niet opnieuw gevraagd`() {
        val records = listOf(record(item(1), BackupStatus.KEEP), record(item(2), BackupStatus.TRASHED))
        assertTrue(plan(emptyList(), records).gone.isEmpty())
    }

    @Test
    fun `een gevraagde foto die terug is staat weer op de telefoon`() {
        val asked = record(item(1), BackupStatus.ASK)
        val result = plan(listOf(item(1)), listOf(asked))
        assertEquals(listOf(asked), result.returned)
        assertEquals(BackupStatus.ON_PHONE, result.updated.single().second.status)
    }

    @Test
    fun `een foto uit de prullenbak die terug is wordt opnieuw bewaard`() {
        val result = plan(listOf(item(1)), listOf(record(item(1), BackupStatus.TRASHED)))
        assertEquals(listOf(item(1)), result.new)
    }
}
