package nl.nasi.app.ui.home

import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.nas.NasPath

/** De twee gescheiden helften van het tabblad Film voor één share. */
class FilmGroups(val films: Set<NasPath>, val home: Set<NasPath>) {
    /** Alleen als er van allebei iets is valt er te kiezen. */
    val both: Boolean get() = films.isNotEmpty() && home.isNotEmpty()

    /** Of de thuisvideo's in beeld staan; zonder films is er niets anders. */
    fun showHome(chosen: Boolean): Boolean = home.isNotEmpty() && (chosen || films.isEmpty())

    fun paths(showHome: Boolean): Set<NasPath> = if (showHome) home else films
}

fun filmGroups(catalog: Catalog, share: String): FilmGroups {
    val films = catalog.films.asSequence().map { it.entry.path } +
        catalog.series.asSequence().flatMap { series -> series.episodes.asSequence().map { it.entry.path } }
    val home = catalog.homeVideos.asSequence().map { it.entry.path }
    return FilmGroups(films.filterTo(HashSet()) { it.share == share }, home.filterTo(HashSet()) { it.share == share })
}
