package nl.nasi.app.ui.music

/** Zo ver schat de klok hooguit vooruit als er geen nieuwe peiling komt. */
private const val MOST_AHEAD = 2_000L

/** Zo dicht bij de gekozen plek telt als aangekomen. */
private const val BEFORE = 800L
private const val AFTER = 1_500L

/**
 * Waar het nummer is: schat tussen twee peilingen van de speler, en houdt na spoelen de gekozen plek vast
 * tot de speler daar is of [holdMs] voorbij is. Alle tijden in milliseconden.
 */
class SeekClock(private val holdMs: Long) {
    var duration = 0L
        private set
    private var position = 0L
    private var polledAt = 0L
    private var playing = false
    private var target: Long? = null
    private var soughtAt = 0L

    fun poll(position: Long, duration: Long, playing: Boolean, now: Long) {
        this.position = position
        this.duration = duration
        this.playing = playing
        polledAt = now
        val wanted = target ?: return
        val since = now - soughtAt
        val arrived = position in (wanted - BEFORE)..(wanted + since + AFTER)
        if (arrived || since >= holdMs) target = null
    }

    fun seek(to: Long, now: Long) {
        target = to
        soughtAt = now
    }

    fun positionAt(now: Long): Long {
        target?.let { if (now - soughtAt < holdMs) return it }
        val ahead = if (playing) (now - polledAt).coerceIn(0L, MOST_AHEAD) else 0L
        val at = position + ahead
        return if (duration > 0) at.coerceAtMost(duration) else at
    }
}
