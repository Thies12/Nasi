package nl.nasi.app.data.library

import nl.nasi.app.data.nas.NasPath

data class EpisodeInfo(val series: String, val season: Int, val episode: Int, val title: String?)

private val SXXEXX = Regex("""(?i)(?<![\p{L}\d])s(\d{1,2})[ ._-]?e(\d{1,3})(?!\d)""")
private val NXM = Regex("""(?i)(?<![\p{L}\d])(\d{1,2})x(\d{2,3})(?!\d)""")
private val SEASON_FOLDER = Regex("""(?i)^(?:(?:seizoen|season)[ ._-]*(\d{1,2})|s(\d{1,2}))$""")
private val NUMBERED = Regex("""(?i)^(?:(?:aflevering|episode|ep|e)[ ._-]*)?(\d{1,3})(?!\d)""")

internal fun seasonOf(folder: String): Int? =
    SEASON_FOLDER.find(folder.trim())?.groupValues?.drop(1)?.first { it.isNotEmpty() }?.toInt()

private fun tidy(text: String): String =
    text.replace('.', ' ').replace('_', ' ').trim(' ', '-', '(', '[').replace(Regex("""\s+"""), " ")

/** Herkent een aflevering aan S01E02, 1x02 of een seizoensmap; anders null. */
fun parseEpisode(path: NasPath): EpisodeInfo? {
    val base = path.name.substringBeforeLast('.')
    val parent = path.parent?.takeIf { !it.isRoot }
    val folderSeason = parent?.let { seasonOf(it.name) }
    val seriesFolder = (if (folderSeason != null) parent.parent else parent)?.takeIf { !it.isRoot }?.name
    val marker = SXXEXX.find(base) ?: NXM.find(base)
    if (marker != null) {
        val (season, episode) = marker.destructured
        val before = tidy(base.substring(0, marker.range.first))
        val series = if (before.isNotEmpty()) cleanTitle("$before.x").title else seriesFolder ?: return null
        val after = tidy(base.substring(marker.range.last + 1))
        // Alleen kwaliteit en dergelijke ("720p") is geen titel.
        val title = after.takeIf { it.isNotEmpty() && cleanTitle("Z $it.x").title != "Z" }?.let { cleanTitle("$it.x").title }
        return EpisodeInfo(series, season.toInt(), episode.toInt(), title)
    }
    if (folderSeason == null || seriesFolder == null) return null
    val number = NUMBERED.find(base) ?: return null
    val rest = tidy(base.substring(number.range.last + 1))
    return EpisodeInfo(seriesFolder, folderSeason, number.groupValues[1].toInt(), rest.ifEmpty { null })
}
