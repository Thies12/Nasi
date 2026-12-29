package nl.nasi.app.data.lock

const val PIN_LENGTH = 4

/** Zo lang na het laatste gebruik blijft de app open. */
const val OPEN_MILLIS = 60 * 60 * 1000L

/**
 * Tijdstip als aantal keer opgestart plus SystemClock.elapsedRealtime: niet de wandklok, dus de klok
 * verzetten helpt niet.
 */
data class Moment(val boot: Int, val elapsed: Long)

/** Of [now] zeker na [then] valt: in dezelfde opstart en niet teruggelopen. */
internal fun follows(then: Moment, now: Moment): Boolean = now.boot == then.boot && now.elapsed >= then.elapsed

/** Milliseconden die van het uur over zijn. */
fun openLeft(usedAt: Moment?, now: Moment): Long {
    if (usedAt == null || !follows(usedAt, now)) return 0
    return (OPEN_MILLIS - (now.elapsed - usedAt.elapsed)).coerceAtLeast(0)
}

/** Wachttijd na zoveel foute pogingen op rij. */
fun waitAfter(failures: Int): Long = when {
    failures < 5 -> 0
    failures == 5 -> 30_000
    failures == 6 -> 60_000
    failures == 7 -> 5 * 60_000
    else -> 15 * 60_000
}

/** Resterende wachttijd. Na opnieuw opstarten staat de hele wachttijd nog open. */
fun waitLeft(failures: Int, failedAt: Moment?, now: Moment): Long {
    val wait = waitAfter(failures)
    if (failedAt == null || !follows(failedAt, now)) return wait
    return (wait - (now.elapsed - failedAt.elapsed)).coerceAtLeast(0)
}
