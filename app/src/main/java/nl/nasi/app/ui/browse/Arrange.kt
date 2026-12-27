package nl.nasi.app.ui.browse

import nl.nasi.app.data.library.normalize
import nl.nasi.app.data.nas.NaturalOrder
import nl.nasi.app.ui.common.formatMonth

enum class Sort(val label: String) { NAME("A-Z"), ADDED("Laatst toegevoegd"), OPENED("Laatst geopend") }

/** Verdeelt in groepen met kopjes. [opened] zijn adressen van geopende bestanden, de laatste eerst. */
fun arrange(items: List<UiItem>, sort: Sort, opened: List<String> = emptyList()): List<Section> = when (sort) {
    Sort.NAME -> items.map { normalize(it.sortTitle) to it }
        .sortedWith(compareBy(NaturalOrder) { it.first })
        .groupBy({ (name, _) -> name.firstOrNull()?.takeIf { it.isLetter() }?.uppercase() ?: "#" }, { it.second })
        .map { (letter, group) -> Section(letter, group) }
    Sort.ADDED -> items.sortedByDescending { it.added }
        .groupBy { formatMonth(it.added) }
        .map { (month, group) -> Section(month, group) }
    Sort.OPENED -> {
        val rank = opened.withIndex().associate { (index, key) -> key to index }
        fun place(item: UiItem) = rank[item.cover?.path?.toUriString()] ?: Int.MAX_VALUE
        listOf(Section(null, items.sortedWith(compareBy<UiItem> { place(it) }.thenByDescending { it.added })))
    }
}
