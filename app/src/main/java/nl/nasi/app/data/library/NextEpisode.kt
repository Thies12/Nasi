package nl.nasi.app.data.library

/**
 * De aflevering om nu te kijken: die waar je in zit, of anders de eerste na de laatst afgekeken aflevering.
 * [started] en [finished] zijn adressen (NasPath.toUriString()), de laatst bekeken achteraan.
 */
fun nextEpisode(series: Series, started: Collection<String>, finished: Collection<String>): Episode? {
    val order = series.episodes.map { it.entry.path.toUriString() }
    val last = (finished.toList() + started.toList()).lastOrNull { it in order } ?: return null
    val index = order.indexOf(last)
    return if (last in started) series.episodes[index] else series.episodes.getOrNull(index + 1)
}
