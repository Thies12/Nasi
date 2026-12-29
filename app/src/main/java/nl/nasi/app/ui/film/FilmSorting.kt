package nl.nasi.app.ui.film

import nl.nasi.app.data.library.Video
import nl.nasi.app.data.library.normalize
import nl.nasi.app.data.nas.NaturalOrder

enum class FilmSort(val label: String) { NAME("A-Z"), ADDED("Nieuwst toegevoegd"), YEAR("Jaar") }

/** Op titel, nieuwste bestand eerst, of nieuwste jaartal eerst (zonder jaartal achteraan). */
fun sortFilms(films: List<Video>, sort: FilmSort): List<Video> {
    val byName = films.sortedWith(compareBy(NaturalOrder) { normalize(it.title) })
    return when (sort) {
        FilmSort.NAME -> byName
        FilmSort.ADDED -> byName.sortedByDescending { it.entry.modified }
        FilmSort.YEAR -> byName.sortedByDescending { it.year ?: 0 }
    }
}
