package nl.nasi.app.data.transfer

import nl.nasi.app.data.nas.NasException

private const val MAX_ATTEMPTS = 4

/** Alleen een weggevallen of onbereikbare NAS is het proberen waard. */
internal fun shouldRetry(reason: NasException.Reason, attemptsDone: Int): Boolean =
    attemptsDone < MAX_ATTEMPTS &&
        (reason == NasException.Reason.UNREACHABLE || reason == NasException.Reason.INTERRUPTED)
