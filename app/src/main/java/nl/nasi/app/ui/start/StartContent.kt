package nl.nasi.app.ui.start

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.settings.Progress

private const val ROW = 20

data class Shelf(val title: String, val entries: List<NasEntry>, val wide: Boolean = false)

data class Hero(val entry: NasEntry, val label: String, val progress: Float? = null)

data class StartContent(val hero: Hero?, val shelves: List<Shelf>)

/** Kiest wat er op Start staat. Lege rijen vallen weg. */
fun startContent(index: MediaIndex?, progress: Progress, account: NasAccount?): StartContent {
    val newest = index?.items.orEmpty().sortedByDescending { it.modified }
    val videos = newest.filter { it.kind == FileKind.VIDEO }
    val photos = newest.filter { it.kind == FileKind.IMAGE }
    val known = (index?.items.orEmpty() + progress.recent).associateBy { it.path.toUriString() }
    // De laatst bekeken video staat achteraan in de posities.
    val unfinished = progress.positions.keys.reversed().mapNotNull { known[it] }
    val shelves = listOf(
        Shelf("Verder kijken", unfinished.take(ROW), wide = true),
        Shelf("Laatst geopend", progress.recent.take(ROW)),
        Shelf("Nieuwe video's", videos.take(ROW), wide = true),
        Shelf("Nieuwe foto's", photos.take(ROW)),
        Shelf("Muziek", newest.filter { it.kind == FileKind.AUDIO }.take(ROW)),
        Shelf(
            "Gezamenlijk",
            newest.filter { it.path.share == account?.sharedShare }.take(ROW),
            wide = true,
        ),
    ).filter { it.entries.isNotEmpty() }
    return StartContent(hero(unfinished.firstOrNull(), videos.firstOrNull() ?: photos.firstOrNull(), progress), shelves)
}

private fun hero(unfinished: NasEntry?, newest: NasEntry?, progress: Progress): Hero? {
    if (unfinished != null) {
        val position = progress.positions.getValue(unfinished.path.toUriString())
        val done = if (position.durationMs > 0) position.positionMs / position.durationMs.toFloat() else null
        return Hero(unfinished, "Verder kijken", done)
    }
    return newest?.let { Hero(it, if (it.kind == FileKind.VIDEO) "Nieuwe video" else "Nieuwe foto") }
}
