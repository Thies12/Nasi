package nl.nasi.app.data.backup

/**
 * Voegt twee lijsten van dezelfde persoon op dezelfde NAS samen. Per plek op de NAS wint KEEP, anders de regel
 * uit de laatst gebruikte lijst. Staat een foto ook als weggegooid in de lijst, dan beslist [exists] (kijkt op
 * de NAS) welke van de twee bestanden er echt zijn. [exists] mag een fout gooien; dan verandert er niets.
 */
internal fun mergeBackups(a: BackupData, b: BackupData, exists: (BackupRecord) -> Boolean): BackupData {
    val newer = if (b.usedAt > a.usedAt) b else a
    val older = if (newer === a) b else a
    return newer.copy(
        records = mergeRecords(newer.records + older.records, exists),
        lastAskAt = maxOf(a.lastAskAt, b.lastAskAt),
        warning = newer.warning ?: older.warning,
    )
}

/** [all] begint met de regels uit de laatst gebruikte lijst. */
private fun mergeRecords(all: List<BackupRecord>, exists: (BackupRecord) -> Boolean): List<BackupRecord> {
    val (trashed, others) = all.partition { it.status == BackupStatus.TRASHED }
    val active = LinkedHashMap(
        others.groupBy { it.nasPath }.mapValues { (_, same) ->
            same.firstOrNull { it.status == BackupStatus.KEEP } ?: same.first()
        },
    )
    val bin = trashed.distinctBy { it.nasPath }.filter { gone ->
        val other = active[gone.originalPath]?.takeIf { it.photoId == gone.photoId } ?: return@filter true
        val inTrash = exists(gone)
        if (inTrash && !exists(other)) active.remove(other.nasPath)
        inTrash
    }
    return active.values + bin
}
