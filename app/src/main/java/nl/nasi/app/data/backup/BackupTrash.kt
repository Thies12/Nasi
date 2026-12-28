package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath

const val TRASH_DAYS = 30
private const val DAY_MS = 24L * 60 * 60 * 1000

/** Hoeveel dagen een foto nog terug te halen is. */
fun daysLeft(record: BackupRecord, now: Long = System.currentTimeMillis()): Int =
    (TRASH_DAYS - (now - record.trashedAt) / DAY_MS).toInt().coerceAtLeast(0)

/** Naar de prullenbak, terugzetten en na 30 dagen echt weg. Blokkeert; nooit twee tegelijk. */
internal class BackupTrash {

    /** Geeft per mislukte foto de uitleg. */
    @Synchronized
    fun moveToTrash(client: NasClient, store: BackupStore, records: List<BackupRecord>): Map<BackupRecord, String> =
        each(records.filter { it.status == BackupStatus.ASK }) { record ->
            val target = trashPlace(record.nasPath)
            val place = move(client, record, target)
            // Al weg van de NAS: dan hoeft er niets meer gevraagd te worden.
            if (place == null) {
                store.remove(record)
            } else {
                store.replace(
                    record,
                    record.copy(
                        status = BackupStatus.TRASHED,
                        nasPath = place,
                        originalPath = record.nasPath,
                        trashedAt = System.currentTimeMillis(),
                    ),
                )
            }
        }

    /** Terug op de oude plek; er wordt niet opnieuw naar gevraagd. */
    @Synchronized
    fun restore(client: NasClient, store: BackupStore, records: List<BackupRecord>): Map<BackupRecord, String> =
        each(records.filter { it.status == BackupStatus.TRASHED }) { record ->
            val place = move(client, record, checkNotNull(record.originalPath))
                ?: throw NasException(NasException.Reason.NOT_FOUND)
            store.replace(
                record,
                record.copy(status = BackupStatus.KEEP, nasPath = place, originalPath = null, trashedAt = 0),
            )
        }

    /** Alleen wat langer dan 30 dagen in de prullenbak zit. */
    @Synchronized
    fun cleanUp(client: NasClient, store: BackupStore, now: Long = System.currentTimeMillis()) {
        val expired = store.data.value.withStatus(BackupStatus.TRASHED)
            .filter { now - it.trashedAt >= TRASH_DAYS * DAY_MS }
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
