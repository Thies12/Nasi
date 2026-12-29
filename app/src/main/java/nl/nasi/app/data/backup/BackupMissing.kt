package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath

/**
 * Van welke foto's waar nog naar gevraagd wordt het bestand zeker niet meer op de NAS staat. Elke map wordt een
 * keer opgevraagd met [list]. Wat daar niet in staat wordt nog met [stat] nagekeken, want verborgen bestanden
 * staan niet in de lijst. Bij een fout in de verbinding of de toegang komt die fout naar buiten.
 */
internal fun missingAsked(
    records: List<BackupRecord>,
    list: (NasPath) -> List<NasEntry>,
    stat: (NasPath) -> Unit,
): Set<NasPath> = records.filter { it.status == BackupStatus.ASK }
    .groupBy { it.nasPath.parent!! }
    .flatMap { (folder, asked) ->
        val names = namesIn(folder, list)
        asked.map { it.nasPath }.filter { it.name !in names && !exists(it, stat) }
    }
    .toSet()

/** Een map die niet bestaat is leeg, maar alleen als de gedeelde map zelf wel te lezen is. */
private fun namesIn(folder: NasPath, list: (NasPath) -> List<NasEntry>): Set<String> = try {
    list(folder).mapTo(HashSet()) { it.name }
} catch (error: NasException) {
    if (error.reason != NasException.Reason.NOT_FOUND) throw error
    list(NasPath(folder.share))
    emptySet()
}

private fun exists(path: NasPath, stat: (NasPath) -> Unit): Boolean = try {
    stat(path)
    true
} catch (error: NasException) {
    if (error.reason != NasException.Reason.NOT_FOUND) throw error
    false
}
