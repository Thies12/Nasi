package nl.nasi.app.ui.film

import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.library.filmEntries
import nl.nasi.app.data.library.normalize
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NaturalOrder
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.seriesItem
import nl.nasi.app.ui.browse.videoItem
import nl.nasi.app.ui.common.formatMonth

/** Wat er op het tabblad Film staat. [videos] zijn per tegel de bestanden erachter. */
internal class FilmContent(
    val series: List<UiItem>,
    val films: List<UiItem>,
    val videos: Map<String, List<NasEntry>>,
    val paths: Set<NasPath>,
    val posters: Map<NasPath, NasEntry>,
    /** Of er in deze share eigen video's zijn (die staan bij Foto's). */
    val ownVideos: Boolean,
) {
    val empty: Boolean get() = series.isEmpty() && films.isEmpty()
}

/** [own] is het overzicht van de gekozen share. */
internal fun filmContent(own: Catalog, sort: FilmSort): FilmContent {
    val videos = HashMap<String, List<NasEntry>>()
    val series = own.series.sortedWith(compareBy(NaturalOrder) { normalize(it.title) }).map { one ->
        seriesItem(one, own.posters[one.cover.path]).also { item -> videos[item.key] = one.episodes.map { it.entry } }
    }
    val films = sortFilms(own.films, sort).map { film ->
        videoItem(film, own.posters[film.entry.path]).copy(subtitle = film.year?.toString())
            .also { videos[it.key] = listOf(film.entry) }
    }
    val paths = filmEntries(own).mapTo(HashSet()) { it.path }
    return FilmContent(series, films, videos, paths, own.posters, own.homeVideos.isNotEmpty())
}

/** Wat de schuifbalk bij een film toont: de letter, de maand of het jaar. */
internal fun scrollLabel(item: UiItem, sort: FilmSort): String = when (sort) {
    FilmSort.NAME -> normalize(item.title).firstOrNull()?.takeIf { it.isLetter() }?.uppercase() ?: "#"
    FilmSort.ADDED -> formatMonth(item.added)
    FilmSort.YEAR -> item.subtitle ?: "Onbekend"
}
