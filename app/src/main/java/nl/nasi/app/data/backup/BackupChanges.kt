package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasPath

/*
 * Elke wijziging zoekt de regel op zijn plek op de NAS op en past de regel aan zoals die nu is, niet zoals een
 * scherm of een lopende ronde hem eerder las. Alleen de gebruiker haalt KEEP weg.
 */

/** Past [change] toe op de regels met een van deze [paths]. */
internal fun BackupData.changing(paths: Set<NasPath>, change: (BackupRecord) -> BackupRecord): BackupData =
    if (paths.isEmpty()) this
    else copy(records = records.map { if (it.nasPath in paths) change(it) else it })

/** De gebruiker: deze blijven op de NAS. */
internal fun BackupData.keeping(paths: Set<NasPath>): BackupData = changing(paths) {
    if (it.status == BackupStatus.ASK || it.status == BackupStatus.ON_PHONE) it.copy(status = BackupStatus.KEEP) else it
}

/** De gebruiker bedenkt zich: hier toch weer naar vragen. */
internal fun BackupData.unkeeping(paths: Set<NasPath>): BackupData = changing(paths) {
    if (it.status == BackupStatus.KEEP) it.copy(status = BackupStatus.ASK) else it
}

/** Van de telefoon verwijderd: alleen wat nog gewoon op de telefoon stond gaat naar de vraag. */
internal fun BackupData.asking(gone: List<BackupRecord>): BackupData =
    changing(gone.mapTo(HashSet()) { it.nasPath }) {
        if (it.status == BackupStatus.ON_PHONE) it.copy(status = BackupStatus.ASK) else it
    }

/** Het bestand staat niet meer op de NAS, dan valt er niets te vragen. Alleen wat nog gevraagd wordt verdwijnt. */
internal fun BackupData.dropping(paths: Set<NasPath>): BackupData =
    if (paths.isEmpty()) this
    else copy(records = records.filterNot { it.status == BackupStatus.ASK && it.nasPath in paths })

/** Verplaatst, hernoemd of teruggekomen op de telefoon, uit [BackupPlan.updated]. */
internal fun BackupData.following(updated: List<Pair<BackupRecord, BackupRecord>>): BackupData {
    val found = updated.associate { it.first.nasPath to it.second }
    return changing(found.keys) {
        val now = found.getValue(it.nasPath)
        val back = it.status == BackupStatus.ASK && now.status == BackupStatus.ON_PHONE
        it.copy(
            mediaId = now.mediaId,
            volume = now.volume,
            bucketId = now.bucketId,
            name = now.name,
            status = if (back) BackupStatus.ON_PHONE else it.status,
        )
    }
}

/** Een bestand dat (weer) op de NAS staat. Was van dezelfde foto op deze plek al KEEP, dan blijft dat. */
internal fun BackupData.adding(record: BackupRecord): BackupData {
    val old = records.firstOrNull { it.nasPath == record.nasPath }
    val kept = old?.status == BackupStatus.KEEP && old.photoId == record.photoId
    val new = if (kept) record.copy(status = BackupStatus.KEEP) else record
    return copy(records = records.filter { it.nasPath != record.nasPath } + new)
}
