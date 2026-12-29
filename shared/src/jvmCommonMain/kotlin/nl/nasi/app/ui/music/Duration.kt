package nl.nasi.app.ui.music

import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.common.formatTime

/**
 * De duur van de speler; weet die hem nog niet (begin van een nummer), dan wat in het bestand stond. 0 is
 * onbekend.
 */
internal fun knownDuration(player: Long, song: NasEntry?, tags: Map<String, TrackTags>): Long {
    if (player > 0 || song == null) return player.coerceAtLeast(0)
    val own = tags[song.path.toUriString()]?.takeIf { it.modified == song.modified && it.size == song.size }
    return own?.durationMs?.coerceAtLeast(0) ?: 0
}

/** Het deel van de balk dat vol is; leeg zolang de duur onbekend is. */
internal fun progressOf(position: Long, duration: Long): Float =
    if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

internal fun endLabel(duration: Long): String = if (duration > 0) formatTime(duration) else "-:--"
