package nl.nasi.app.data.library

data class CleanTitle(val title: String, val year: Int? = null)

private val BRACKETS = Regex("""\[[^\]]*]|\{[^}]*\}""")
private val YEAR = Regex("""(?<!\d)(19\d\d|20\d\d)(?![\dpi])""")
private val JUNK = Regex(
    """(?i)(?<![\p{L}\d])(480p|576p|720p|1080[pi]|2160p|4k|uhd|hdr|x264|x265|h264|h265|h 264|h 265|hevc|xvid|divx|""" +
        """bluray|blu-ray|bdrip|brrip|webrip|web-dl|webdl|dvdrip|dvdr|hdtv|hdrip|remux|aac|ac3|dts|nlsubs?|nl subs?|""" +
        """multisubs?|subbed|dubbed|proper|repack|extended|unrated|remastered)(?![\p{L}\d]).*$""",
)
private val SPACES = Regex("""\s+""")

/** "The.Movie.2019.1080p.x264" wordt "The Movie" uit 2019. Blijft er niets over, dan de naam zelf. */
fun cleanTitle(fileName: String): CleanTitle {
    val base = fileName.substringBeforeLast('.', fileName)
    var text = BRACKETS.replace(base, " ")
    // Punten zijn alleen spaties als de naam zelf geen spaties heeft.
    if (' ' !in text.trim()) text = text.replace('.', ' ')
    text = JUNK.replace(text.replace('_', ' '), " ")
    val year = YEAR.findAll(text).lastOrNull { it.range.first > 0 }
    if (year != null) text = text.substring(0, year.range.first)
    text = SPACES.replace(text, " ").trim().trimEnd('(', '-', '.', ',').trim()
    return if (text.isEmpty()) CleanTitle(base) else CleanTitle(text, year?.value?.toInt())
}
