package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath

const val TRASH_DAYS = 30
private const val DAY_MS = 24L * 60 * 60 * 1000

/** Zoveel telt één stap hooguit mee, zodat een klok die vooruit springt niets te vroeg weggooit. */
private const val MAX_STEP_MS = 2 * DAY_MS

/** De tijd sinds de vorige keer kijken die meetelt. */
private fun step(record: BackupRecord, now: Long): Long =
    if (record.checkedAt == 0L) 0L else (now - record.checkedAt).coerceIn(0L, MAX_STEP_MS)

/** De wachttijd bijgewerkt tot [now]. */
internal fun ticked(record: BackupRecord, now: Long): BackupRecord =
    record.copy(waited = record.waited + step(record, now), checkedAt = now)

/** Hoe lang de foto zeker in de prullenbak zit: volgens de klok én volgens wat Nasi zelf zag verstrijken. */
private fun surely(record: BackupRecord, now: Long): Long =
    minOf(now - record.trashedAt, record.waited + step(record, now))

/** Mag hij echt weg. */
internal fun isExpired(record: BackupRecord, now: Long): Boolean = surely(record, now) >= TRASH_DAYS * DAY_MS

/** Hoeveel dagen een foto nog terug te halen is. */
fun daysLeft(record: BackupRecord, now: Long = System.currentTimeMillis()): Int =
    (TRASH_DAYS - surely(record, now) / DAY_MS).toInt().coerceIn(0, TRASH_DAYS)

/** Naar de prullenbak, terugzetten en na 30 dagen echt weg. Blokkeert; nooit twee tegelijk. */
internal class BackupTrash {

    /** Alleen wat op dit moment nog gevraagd wordt gaat weg. Geeft per mislukte foto de uitleg. */
    @Synchronized
    fun moveToTrash(client: NasClient, store: BackupStore, records: List<BackupRecord>): Map<BackupRecord, String> =
        each(records) { chosen ->
            val record = store.data.value.asked().firstOrNull { it.nasPath == chosen.nasPath } ?: return@each
            val target = trashPlace(record.nasPath)
            val place = move(client, record, target)
            // Al weg van de NAS: dan hoeft er niets meer gevraagd te worden.
            if (place == null) {
                store.remove(record)
            } else {
                val now = System.currentTimeMillis()
                store.update { data ->
                    data.changing(setOf(record.nasPath)) {
                        it.copy(
                            status = BackupStatus.TRASHED,
                            nasPath = place,
                            originalPath = record.nasPath,
                            trashedAt = now,
                            waited = 0,
                            checkedAt = now,
                        )
                    }
                }
            }
        }

    /**
     * Haalt vragen weg over foto's die al niet meer op de NAS staan. Hier, zodat het nooit tegelijk met
     * verplaatsen gebeurt. Lukt het kijken niet, dan verandert er niets.
     */
    @Synchronized
    fun dropMissing(client: NasClient, store: BackupStore) {
        val missing = try {
            missingAsked(store.data.value.records, client::list) { client.stat(it) }
        } catch (error: NasException) {
            return
        }
        store.update { it.dropping(missing) }
    }

    /** Terug op de oude plek; er wordt niet opnieuw naar gevraagd. */
    @Synchronized
    fun restore(client: NasClient, store: BackupStore, records: List<BackupRecord>): Map<BackupRecord, String> =
        each(records.filter { it.status == BackupStatus.TRASHED }) { record ->
            val place = move(client, record, checkNotNull(record.originalPath))
                ?: throw NasException(NasException.Reason.NOT_FOUND)
            store.update { data ->
                data.changing(setOf(record.nasPath)) {
                    it.copy(
                        status = BackupStatus.KEEP,
                        nasPath = place,
                        originalPath = null,
                        trashedAt = 0,
                        waited = 0,
                        checkedAt = 0,
                    )
                }
            }
        }

    /** Alleen wat langer dan 30 dagen in de prullenbak zit. */
    @Synchronized
    fun cleanUp(client: NasClient, store: BackupStore, now: Long = System.currentTimeMillis()) {
        store.update { data ->
            data.copy(records = data.records.map { if (it.status == BackupStatus.TRASHED) ticked(it, now) else it })
        }
        val expired = store.data.value.withStatus(BackupStatus.TRASHED).filter { isExpired(it, now) }
        each(expired) { record ->
            try {
                client.deleteTrashed(record.nasPath, record.nasSize)
            } catch (error: NasException) {
                // Bestaat het niet meer, dan is de regel gewoon klaar.
                if (error.reason != NasException.Reason.NOT_FOUND) throw error
            }
            store.remove(record)
        }
    }

    /** Geeft de nieuwe plek, of null als het bestand nergens meer staat. */
    private fun move(client: NasClient, record: BackupRecord, target: NasPath): NasPath? = try {
        client.createFolders(checkNotNull(target.parent))
        client.moveFile(record.nasPath, target, record.nasSize)
    } catch (error: NasException) {
        if (error.reason != NasException.Reason.NOT_FOUND) throw error
        // Een eerdere poging kan toch gelukt zijn: dan staat het al op de nieuwe plek.
        target.takeIf { isThere(client, it, record.nasSize) }
    }

    private fun isThere(client: NasClient, path: NasPath, size: Long): Boolean = try {
        val entry = client.stat(path)
        !entry.isFolder && entry.size == size
    } catch (error: NasException) {
        if (error.reason != NasException.Reason.NOT_FOUND) throw error
        false
    }

    private fun each(records: List<BackupRecord>, action: (BackupRecord) -> Unit): Map<BackupRecord, String> {
        val failed = LinkedHashMap<BackupRecord, String>()
        for (record in records) {
            try {
                action(record)
            } catch (error: NasException) {
                failed[record] = error.message.orEmpty()
            }
        }
        return failed
    }
}
