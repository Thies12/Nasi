package nl.nasi.desktop.video

import java.util.Locale

/** Een geluids- of ondertitelspoor. */
data class MediaTrack(val id: Int, val name: String, val selected: Boolean)

private val DUTCH = Locale.forLanguageTag("nl-NL")
private val SUBTITLE_TYPES = setOf("srt", "ass", "ssa", "vtt")

/** De lettercodes van drie in videobestanden, ook de oude ("dut"), naar die van twee. */
private val THREE_LETTERS: Map<String, String> by lazy {
    Locale.getISOLanguages().associateBy { Locale.forLanguageTag(it).isO3Language } +
        mapOf("dut" to "nl", "ger" to "de", "fre" to "fr", "chi" to "zh", "gre" to "el", "cze" to "cs")
}

/** "nl" en "nld" worden "Nederlands"; wat geen taal is blijft zoals het was. */
fun languageName(code: String): String {
    val short = THREE_LETTERS[code.lowercase()] ?: code
    val name = Locale.forLanguageTag(short).getDisplayLanguage(DUTCH)
    return if (name.isEmpty() || name.equals(short, ignoreCase = true)) code
    else name.replaceFirstChar { it.titlecase(DUTCH) }
}

/**
 * De ondertitelbestanden bij [video] uit de namen in dezelfde map, met hoe ze heten in het menu:
 * "Film.srt", "Film.nl.srt" en "Film - Engels.srt" horen bij "Film.mp4".
 */
fun subtitlesFor(video: String, names: List<String>): List<Pair<String, String>> {
    val base = video.substringBeforeLast('.')
    return names.mapNotNull { name ->
        if (name.substringAfterLast('.').lowercase() !in SUBTITLE_TYPES) return@mapNotNull null
        val own = name.substringBeforeLast('.')
        if (!own.startsWith(base, ignoreCase = true)) return@mapNotNull null
        val rest = own.substring(base.length)
        // "Film 2.srt" hoort bij een andere film.
        if (rest.isNotEmpty() && rest.first() !in ".-_ ") return@mapNotNull null
        if (rest.startsWith(" ") && !rest.trimStart().startsWith("-")) return@mapNotNull null
        val label = rest.trim(' ', '.', '-', '_')
        name to (if (label.isEmpty()) "Ondertiteling" else languageName(label))
    }
}
