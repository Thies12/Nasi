package nl.nasi.link

private const val GAP_MS = 10_000L
private const val WINDOW_MS = 10 * 60_000L
private const val PER_WINDOW = 5

/**
 * Waakt over de koppelcode op de tv: één tegelijk, twee minuten geldig, vijf pogingen, en niet vaker dan een
 * paar keer per tien minuten een nieuwe, zodat niemand op de wifi steeds een code op het scherm kan zetten.
 */
class PairingGate(
    private val now: () -> Long = { System.nanoTime() / 1_000_000 },
    private val newCode: () -> String = { "%06d".format(random.nextInt(1_000_000)) },
) {
    sealed interface Opened {
        class Code(val code: String) : Opened
        data object Busy : Opened
        data object Wait : Opened
    }

    enum class Verdict { OK, WRONG, TOO_MANY, EXPIRED }

    private var code: String? = null
    private var since = 0L
    private var tries = 0
    private var closedAt: Long? = null
    private val shown = ArrayDeque<Long>()

    @Synchronized
    fun open(): Opened {
        val time = now()
        if (code != null) {
            if (time - since < Link.CODE_VALID_MS) return Opened.Busy
            close()
        }
        while (shown.isNotEmpty() && time - shown.first() >= WINDOW_MS) shown.removeFirst()
        val last = closedAt
        if (shown.size >= PER_WINDOW || (last != null && time - last < GAP_MS)) return Opened.Wait
        val fresh = newCode()
        code = fresh
        since = time
        tries = 0
        shown.addLast(time)
        return Opened.Code(fresh)
    }

    /** [matches] kijkt of het bewijs van de telefoon bij de code past. */
    @Synchronized
    fun check(matches: (String) -> Boolean): Verdict {
        val current = code ?: return Verdict.EXPIRED
        if (now() - since >= Link.CODE_VALID_MS) return Verdict.EXPIRED.also { close() }
        if (matches(current)) {
            // Gelukt: de teller voor nieuwe codes begint opnieuw.
            code = null
            shown.clear()
            closedAt = null
            return Verdict.OK
        }
        if (++tries >= Link.CODE_TRIES) return Verdict.TOO_MANY.also { close() }
        return Verdict.WRONG
    }

    @Synchronized
    fun close() {
        if (code == null) return
        code = null
        closedAt = now()
    }
}
