package nl.nasi.app.cast.sonos

private const val END_MARGIN_MS = 4_000L
private const val NEVER_STARTED_MS = 8_000L
private const val EMPTY_POLLS = 3

/** Wat de app na het kijken op de speaker moet doen. */
enum class Follow {
    /** Niets: ons nummer staat er nog. */
    STAY,

    /** De speaker is zelf doorgegaan naar het klaargezette volgende nummer. */
    ADVANCED,

    /** Het nummer is uit en de speaker staat stil. */
    ENDED,

    /** De speaker kan dit nummer niet afspelen. */
    REFUSED,

    /** Een andere app heeft de speaker overgenomen: niet meer sturen. */
    TAKEN,

    /** De speaker volgt nu een andere groep. */
    GROUPED,
}

/** Volgt het nummer dat nu op de speaker hoort te staan, van kijken tot kijken. */
class SonosWatch(private val current: String, private val next: String?, private val since: Long) {
    private var started = false
    private var position = 0L
    private var duration = 0L
    private var empty = 0

    /** [ours] zijn alle adressen die van ons zijn; [now] is de tijd in milliseconden. */
    fun see(status: SonosStatus, ours: Set<String>, now: Long): Follow {
        val uri = status.trackUri
        if (uri.startsWith("x-rincon:")) return Follow.GROUPED
        if (uri.isEmpty()) return if (++empty >= EMPTY_POLLS) Follow.TAKEN else Follow.STAY
        empty = 0
        if (uri == next) return Follow.ADVANCED
        // Een eerder nummer van ons dat nog even gemeld wordt, is geen overname.
        if (uri != current) return if (uri in ours) Follow.STAY else Follow.TAKEN
        if (status.state == "STOPPED") return stopped(status, now)
        if (status.state == "PLAYING") started = true
        if (status.positionMs > 0) position = status.positionMs
        if (status.durationMs > 0) duration = status.durationMs
        return Follow.STAY
    }

    private fun stopped(status: SonosStatus, now: Long): Follow = when {
        status.health != "OK" -> Follow.REFUSED
        started && duration > 0 && position >= duration - END_MARGIN_MS -> Follow.ENDED
        !started && now - since > NEVER_STARTED_MS -> Follow.REFUSED
        // Iemand drukte op stop: dan blijft het stil.
        else -> Follow.STAY
    }
}
