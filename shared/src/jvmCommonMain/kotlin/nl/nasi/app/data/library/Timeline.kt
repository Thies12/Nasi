package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import java.time.Instant
import java.time.ZoneId

/** Een foto met het moment waarop hij gemaakt is; één keer uitgerekend. [month] is 1 t/m 12. */
data class Photo(val entry: NasEntry, val taken: Long, val year: Int, val month: Int)

/** De tijdlijn: nieuwste eerst. Het overzicht en het bladeren door foto's gebruiken allebei deze volgorde. */
fun timeline(images: List<NasEntry>, zone: ZoneId = ZoneId.systemDefault()): List<Photo> = images
    .map { entry ->
        val taken = takenAt(entry)
        val date = Instant.ofEpochMilli(taken).atZone(zone)
        Photo(entry, taken, date.year, date.monthValue)
    }
    .sortedByDescending { it.taken }

/** Alleen de foto's van één gedeelde map; null is alles. */
fun List<Photo>.inShare(share: String?): List<Photo> =
    if (share == null) this else filter { it.entry.path.share == share }
