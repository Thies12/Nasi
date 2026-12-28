package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

private val TYPES = setOf("jpg", "jpeg", "png", "webp")
private val FILM_NAMES = listOf("poster", "cover", "folder", "movie")
private val SERIES_NAMES = listOf("poster", "cover", "folder")

/** Per map de afbeeldingen, op naam zonder extensie in kleine letters. */
private typealias Pictures = Map<NasPath, Map<String, NasEntry>>

private fun picturesOf(images: List<NasEntry>): Pictures =
    images.filter { it.path.extension in TYPES }
        .groupBy { it.path.parent!! }
        .mapValues { (_, files) -> files.associateBy { it.name.substringBeforeLast('.').lowercase() } }

private fun Pictures.find(folder: NasPath, names: List<String>): NasEntry? {
    val inside = get(folder) ?: return null
    return names.firstNotNullOfOrNull { inside[it] }
}

private fun baseOf(video: NasEntry) = video.name.substringBeforeLast('.').lowercase()

/**
 * Zoekt bij elke video een poster; de sleutel is het pad van de video.
 * Bij eigen video's telt alleen "naam-poster": een foto met dezelfde naam is daar een gewone foto.
 */
fun findPosters(
    images: List<NasEntry>,
    films: List<NasEntry>,
    home: List<NasEntry>,
    series: List<Series>,
): Map<NasPath, NasEntry> {
    val videos = films + home + series.flatMap { one -> one.episodes.map { it.entry } }
    // Alleen mappen met video's (en die daarboven) doen mee; dat scheelt bij veel foto's veel geheugen.
    val near = videos.flatMapTo(HashSet()) { listOfNotNull(it.path.parent, it.path.parent?.parent) }
    val pictures = picturesOf(images.filter { it.path.parent in near })
    val count = videos.groupingBy { it.path.parent!! }.eachCount()
    val found = HashMap<NasPath, NasEntry>()
    for (video in films) {
        val folder = video.path.parent!!
        val poster = pictures.find(folder, listOf(baseOf(video), "${baseOf(video)}-poster"))
            ?: if (count[folder] == 1) pictures.find(folder, FILM_NAMES) else null
        if (poster != null) found[video.path] = poster
    }
    for (video in home) {
        pictures.find(video.path.parent!!, listOf("${baseOf(video)}-poster"))?.let { found[video.path] = it }
    }
    for (one in series) episodePosters(one, pictures, count, found)
    return found
}

/** Eerst de eigen afbeelding, dan die van het seizoen, dan die van de serie. */
private fun episodePosters(
    series: Series,
    pictures: Pictures,
    count: Map<NasPath, Int>,
    found: MutableMap<NasPath, NasEntry>,
) {
    val own = series.episodes.groupingBy { it.entry.path.parent!! }.eachCount()
    // Een map telt alleen als er niets anders dan deze serie in staat.
    fun onlyThis(folder: NasPath) = (count[folder] ?: 0) == (own[folder] ?: 0)
    for (episode in series.episodes) {
        val video = episode.entry
        val folder = video.path.parent!!
        val season = "season%02d-poster".format(episode.season)
        val above = folder.parent?.takeIf { !folder.isRoot && seasonOf(folder.name) != null }
        val poster = pictures.find(folder, listOf(baseOf(video), "${baseOf(video)}-poster"))
            ?: listOfNotNull(folder, above).filter(::onlyThis)
                .firstNotNullOfOrNull { pictures.find(it, listOf(season) + SERIES_NAMES) }
        if (poster != null) found[video.path] = poster
    }
}
