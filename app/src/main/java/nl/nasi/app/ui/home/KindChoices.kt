package nl.nasi.app.ui.home

import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.library.VideoKind
import nl.nasi.app.data.nas.NasPath

/**
 * Wat het menu van [folder] aanbiedt: alleen de soort die iets verandert, bij een gemengde map allebei. Is er
 * op precies deze map zelf gekozen ([chosen]), dan ook null: weer automatisch bepalen.
 */
fun kindChoices(catalog: Catalog, folder: NasPath, chosen: Boolean): List<VideoKind?> {
    val inside = if (folder.isRoot) "" else folder.path + "/"
    fun under(path: NasPath) = path.share == folder.share && path.path.startsWith(inside)
    val films = catalog.films.any { under(it.entry.path) } ||
        catalog.series.any { series -> series.episodes.any { under(it.entry.path) } }
    val home = catalog.homeVideos.any { under(it.entry.path) }
    return buildList {
        if (films) add(VideoKind.HOME)
        if (home) add(VideoKind.FILM)
        if (chosen) add(null)
    }
}
