package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

/** Een film (of serie) om te kijken, of een eigen video. */
enum class VideoKind { FILM, HOME }

/** De keuzes met voor [folder] (een map of een los bestand) de keuze [kind]; null haalt hem weg. */
fun Map<NasPath, VideoKind>.choosing(folder: NasPath, kind: VideoKind?): Map<NasPath, VideoKind> =
    if (kind == null) this - folder else this + (folder to kind)

private val FILM_FOLDERS = setOf("films", "film", "movies", "movie", "speelfilms")
private val HOME_FOLDERS = setOf("eigen", "eigen videos", "camera", "dcim", "telefoon", "gopro", "thuisvideos")

/** Een mapnaam met een woord dat hierop eindigt ziet er persoonlijk uit. */
private val HOME_WORDS = listOf(
    "camera", "telefoon", "mobiel", "gopro", "dcim", "filmpje", "filmpjes", "vakantie", "kamp", "verjaardag",
    "bruiloft", "thuisvideos",
)

/** "2006-04", "2012-05-05", "2004_0930" of "20040930"; een los getal als "2012" of "1917" niet. */
private val DATE = Regex(
    """(?<!\d)(?:19|20)\d\d(?:[-_. ](?:0[1-9]|1[0-2])(?:[-_. ]?(?:0[1-9]|[12]\d|3[01]))?|""" +
        """(?:0[1-9]|1[0-2])(?:0[1-9]|[12]\d|3[01]))(?![\p{L}\d])""",
)
private val TITLE_YEAR = Regex("""\((?:19|20)\d\d\)""")

/** "Titel (2013)": altijd een film. */
private fun hasTitleYear(name: String): Boolean = '(' in name && TITLE_YEAR.containsMatchIn(name)

/** Of een mapnaam op eigen opnames wijst. */
internal fun looksPersonal(folder: String): Boolean {
    if (DATE.containsMatchIn(folder)) return true
    val name = normalize(folder)
    if (name in HOME_FOLDERS || " eigen videos " in " $name ") return true
    return name.split(' ').any { word -> HOME_WORDS.any(word::endsWith) }
}

/** Of een map zo heet dat er films in horen. */
internal fun isFilmFolder(name: String): Boolean = normalize(name) in FILM_FOLDERS

/** Wat een map, samen met de mappen erboven, over zijn video's zegt. */
private class FolderHint(val chosen: VideoKind?, val personal: Boolean, val titled: Boolean, val films: Boolean)

/**
 * Deelt video's in bij films of thuisvideo's. [choices] zijn de keuzes van de gebruiker per map; [folders] en
 * [videos] zijn nodig om te weten welke shares een filmmap hebben. Elke map wordt maar een keer bekeken.
 */
class VideoSorter(
    private val choices: Map<NasPath, VideoKind>,
    folders: List<NasEntry>,
    videos: List<NasEntry>,
) {
    private val hints = HashMap<NasPath, FolderHint>()
    private val withFilms: Set<String> = HashSet<String>().also { shares ->
        folders.forEach { if (isFilmFolder(it.name)) shares.add(it.path.share) }
        videos.forEach { if (hint(it.path.parent!!).films) shares.add(it.path.share) }
    }

    private fun hint(folder: NasPath): FolderHint {
        hints[folder]?.let { return it }
        val above = folder.parent?.let(::hint)
        val made = if (above == null) {
            FolderHint(choices[folder], personal = false, titled = false, films = false)
        } else {
            FolderHint(
                chosen = choices[folder] ?: above.chosen,
                personal = above.personal || looksPersonal(folder.name),
                titled = above.titled || hasTitleYear(folder.name),
                films = above.films || isFilmFolder(folder.name),
            )
        }
        hints[folder] = made
        return made
    }

    /** Een video die geen aflevering is. [year] is het jaartal achter de titel, als dat er is. */
    fun kindOf(video: NasEntry, year: Int?): VideoKind {
        // Een keuze voor dit ene bestand gaat voor die van de map.
        choices[video.path]?.let { return it }
        val folder = hint(video.path.parent!!)
        folder.chosen?.let { return it }
        return when {
            isCameraName(video.name) -> VideoKind.HOME
            folder.titled || hasTitleYear(video.name) -> VideoKind.FILM
            folder.personal -> VideoKind.HOME
            folder.films -> VideoKind.FILM
            // Zonder filmmap op de share is een jaartal achter de titel genoeg.
            video.path.share !in withFilms && year != null -> VideoKind.FILM
            else -> VideoKind.HOME
        }
    }

    /** Een aflevering blijft bij de series, tenzij de gebruiker of de map zegt dat het thuisvideo's zijn. */
    fun isHomeEpisode(video: NasEntry): Boolean {
        choices[video.path]?.let { return it == VideoKind.HOME }
        val folder = hint(video.path.parent!!)
        folder.chosen?.let { return it == VideoKind.HOME }
        return folder.personal && !folder.titled && !hasTitleYear(video.name)
    }
}
