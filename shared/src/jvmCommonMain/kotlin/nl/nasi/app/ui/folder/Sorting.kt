package nl.nasi.app.ui.folder

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NaturalOrder
import nl.nasi.app.data.settings.SortOrder

val SortOrder.label: String
    get() = when (this) {
        SortOrder.NAME -> "Naam"
        SortOrder.DATE -> "Datum"
        SortOrder.SIZE -> "Grootte"
    }

/** Mappen altijd eerst; nieuwste en grootste bovenaan. */
fun List<NasEntry>.sortedBy(order: SortOrder): List<NasEntry> {
    val byName = compareBy(NaturalOrder, NasEntry::name)
    val chosen = when (order) {
        SortOrder.NAME -> byName
        SortOrder.DATE -> compareByDescending<NasEntry> { it.modified }.then(byName)
        SortOrder.SIZE -> compareByDescending<NasEntry> { it.size }.then(byName)
    }
    return sortedWith(compareByDescending<NasEntry> { it.isFolder }.then(chosen))
}
