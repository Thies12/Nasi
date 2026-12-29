package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val VOLUME = "external_primary"
private val ALBUMS = setOf("camera", "andere")

class BackupKeepTest {
    @get:Rule val folder = TemporaryFolder()

    private val phone = PhoneItem(1, VOLUME, "a.jpg", size = 10, taken = 1000, bucketId = "camera")
    private val copy = phone.copy(mediaId = 2, bucketId = "andere")

    private fun record(item: PhoneItem, status: BackupStatus, name: String = item.name) = BackupRecord(
        item.mediaId, item.volume, item.bucketId, item.name, item.size, item.taken,
        NasPath("map").child(name), status = status,
    )

    private fun plan(items: List<PhoneItem>, data: BackupData) =
        planBackup(items, data.records, ALBUMS, true, setOf(VOLUME))

    private fun BackupData.statuses() = records.map { it.status }

    private val asked = BackupData(records = listOf(record(phone, BackupStatus.ASK)))
    private val path = setOf(asked.records.single().nasPath)

    @Test
    fun `houden staat meteen op schijf en is terug te draaien`() {
        val file = folder.newFolder().resolve("lijst.json")
        val store = BackupStore(file)
        store.add(asked.records.single())
        store.update { it.keeping(path) }
        assertEquals(listOf(BackupStatus.KEEP), BackupStore(file).data.value.statuses())
        store.update { it.unkeeping(path) }
        assertEquals(listOf(BackupStatus.ASK), BackupStore(file).data.value.statuses())
    }

    @Test
    fun `een lopende back-up schrijft niet over houden heen`() {
        // De ronde las de lijst voordat de gebruiker koos.
        val returned = plan(listOf(phone), asked)
        val onPhone = BackupData(records = listOf(record(phone, BackupStatus.ON_PHONE)))
        val gone = plan(emptyList(), onPhone)
        val chosen = asked.keeping(path)

        assertEquals(listOf(BackupStatus.KEEP), chosen.following(returned.updated).statuses())
        assertEquals(listOf(BackupStatus.KEEP), chosen.asking(gone.gone).statuses())
        assertEquals(listOf(BackupStatus.KEEP), chosen.adding(record(phone, BackupStatus.ON_PHONE)).statuses())
    }

    @Test
    fun `houden werkt ook als de ronde de regel net veranderde`() {
        val moved = asked.changing(path) { it.copy(bucketId = "andere") }
        assertEquals(listOf(BackupStatus.KEEP), moved.keeping(path).statuses())
    }

    @Test
    fun `een kopie van wat mag blijven wordt niet gevraagd`() {
        val second = record(copy, BackupStatus.ASK, "a (2).jpg")
        val data = BackupData(records = listOf(record(phone, BackupStatus.KEEP), second))
        assertTrue(data.asked().isEmpty())
        val onPhone = data.changing(setOf(second.nasPath)) { it.copy(status = BackupStatus.ON_PHONE) }
        assertTrue(plan(emptyList(), onPhone).gone.isEmpty())
    }

    @Test
    fun `een kopie van wat mag blijven wordt niet nog eens verstuurd`() {
        val kept = BackupData(records = listOf(record(phone, BackupStatus.KEEP)))
        assertTrue(plan(listOf(phone, copy), kept).new.isEmpty())
    }

    private fun returnsAs(back: PhoneItem) {
        val data = asked.keeping(path)
        val returned = plan(listOf(back), data)
        assertTrue(returned.new.isEmpty())
        // De inhoud is gelijk; daarna is er niets meer te vergelijken.
        val checked = checkLoose(returned.loose, { false }) { _, _ -> true }
        val now = data.following(returned.updated).following(checked.confirmed)
        assertTrue(plan(listOf(back), now).loose.isEmpty())
        assertEquals(listOf(BackupStatus.KEEP), now.statuses())
        assertEquals("a.jpg", now.records.single().name)
        assertTrue(plan(listOf(back), now).new.isEmpty())
        val again = plan(emptyList(), now)
        assertTrue(again.gone.isEmpty())
        assertTrue(now.asking(again.gone).asked().isEmpty())
    }

    @Test
    fun `hernoemd teruggekomen wordt herkend aan moment en grootte`() {
        returnsAs(phone.copy(mediaId = 7, name = "b.jpg"))
    }

    @Test
    fun `zonder datum teruggekomen wordt herkend aan naam en grootte`() {
        returnsAs(phone.copy(mediaId = 7, taken = 9000))
    }

    @Test
    fun `een andere foto van dezelfde grootte is niet de gehouden foto`() {
        val data = asked.keeping(path)
        val other = phone.copy(mediaId = 7, name = "b.jpg", taken = 2000)
        assertEquals(listOf(other), plan(listOf(other), data).new)
        // Met de echte erbij blijft de andere nieuw.
        val back = phone.copy(mediaId = 8, name = "c.jpg")
        val found = plan(listOf(other, back), data)
        assertEquals(listOf(other), found.new)
        assertEquals(listOf(back), found.loose.map { it.item })
    }

    @Test
    fun `elk bestand hoort bij een regel`() {
        val data = asked.keeping(path)
        val first = phone.copy(mediaId = 7, name = "b.jpg")
        val second = phone.copy(mediaId = 8, name = "c.jpg")
        val checked = checkLoose(plan(listOf(first, second), data).loose, { false }) { _, _ -> true }
        assertEquals(listOf(first.mediaId), checked.confirmed.map { it.second.mediaId })
        assertEquals(listOf(second), checked.new)
    }

    @Test
    fun `zonder gekozen houden telt alleen de grootte niet`() {
        val back = phone.copy(mediaId = 7, name = "b.jpg")
        assertEquals(listOf(back), plan(listOf(back), asked).new)
    }

    @Test
    fun `teruggekomen en opnieuw verwijderd wordt niet gevraagd`() {
        var data = asked.keeping(path)
        val back = phone.copy(mediaId = 7)
        val returned = plan(listOf(back), data)
        assertTrue(returned.new.isEmpty())
        data = data.following(returned.updated)
        assertEquals(listOf(BackupStatus.KEEP), data.statuses())
        assertEquals(7L, data.records.single().mediaId)
        val again = plan(emptyList(), data)
        assertTrue(again.gone.isEmpty())
        assertTrue(data.asking(again.gone).asked().isEmpty())
    }
}
