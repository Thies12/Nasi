package nl.nasi.app.data.backup

/** Wat er moet gebeuren na het vergelijken van de telefoon met wat op de NAS staat. */
data class BackupPlan(
    /** Nog niet op de NAS. */
    val new: List<PhoneItem>,
    /** Van de telefoon verwijderd: vragen of ze van de NAS weg mogen. */
    val gone: List<BackupRecord>,
    /** Er werd naar gevraagd, maar ze staan weer op de telefoon. */
    val returned: List<BackupRecord>,
    /** Oude en nieuwe regel: verplaatst, hernoemd of teruggekomen. */
    val updated: List<Pair<BackupRecord, BackupRecord>>,
)

private data class Place(val volume: String, val mediaId: Long)
private data class Same(val name: String, val size: Long, val taken: Long)

private val PhoneItem.place get() = Place(volume, mediaId)
private val PhoneItem.same get() = Same(name, size, taken)
private val BackupRecord.place get() = Place(volume, mediaId)
private val BackupRecord.same get() = Same(name, size, taken)

/**
 * [items] is de hele galerij. [albums] zijn de gekozen albums. [volumes] zijn de opslagplekken die gelezen zijn.
 * Zonder [fullAccess] geldt niets als verwijderd.
 */
fun planBackup(
    items: List<PhoneItem>,
    records: List<BackupRecord>,
    albums: Set<String>,
    fullAccess: Boolean,
    volumes: Set<String>,
): BackupPlan {
    // Wat in de prullenbak zit telt niet mee: komt die foto terug, dan wordt hij opnieuw bewaard.
    val active = records.filter { it.status != BackupStatus.TRASHED }
    val byPlace = items.associateBy { it.place }
    val bySame = items.groupBy { it.same }
    val found = match(active, byPlace, bySame)

    val returned = active.filter { it.status == BackupStatus.ASK && (it in found || it.same in bySame) }
    val updated = active.mapNotNull { record ->
        var now = found[record]?.let {
            record.copy(mediaId = it.mediaId, volume = it.volume, bucketId = it.bucketId, name = it.name)
        } ?: record
        if (record in returned) now = now.copy(status = BackupStatus.ON_PHONE)
        if (now == record) null else record to now
    }
    val gone = if (!fullAccess) emptyList() else active.filter { record ->
        record.status == BackupStatus.ON_PHONE && record !in found &&
            record.volume in volumes && record.bucketId in albums &&
            record.same !in bySame &&
            // Op dezelfde plek onder dezelfde naam staat nog iets: bewerkt, niet verwijderd.
            byPlace[record.place]?.name != record.name
    }
    val claimed = found.values.mapTo(HashSet()) { it.place }
    val new = items.filter { it.place !in claimed && it.bucketId in albums && it.size > 0 }
    return BackupPlan(new, gone, returned, updated)
}

/** Welke regel bij welk bestand op de telefoon hoort; elk bestand hoort bij hooguit één regel. */
private fun match(
    records: List<BackupRecord>,
    byPlace: Map<Place, PhoneItem>,
    bySame: Map<Same, List<PhoneItem>>,
): Map<BackupRecord, PhoneItem> {
    val found = HashMap<BackupRecord, PhoneItem>()
    val claimed = HashSet<Place>()
    fun claim(record: BackupRecord, item: PhoneItem) {
        found[record] = item
        claimed += item.place
    }
    for (record in records) {
        val item = byPlace[record.place] ?: continue
        val matches = item.size == record.size && (item.name == record.name || item.taken == record.taken)
        if (matches && item.place !in claimed) claim(record, item)
    }
    // Onder een ander nummer of in een ander album: verplaatst.
    for (record in records) {
        if (record in found) continue
        bySame[record.same]?.firstOrNull { it.place !in claimed }?.let { claim(record, it) }
    }
    return found
}
