package nl.nasi.tv.logic

import nl.nasi.link.LinkMessage.Status
import kotlin.math.abs

private const val EVERY_MS = 1_000L
private const val JUMP_MS = 1_500L

/** Stuurt de stand bij elke verandering, en tijdens het spelen hooguit eens per seconde. */
class StatusGate(private val now: () -> Long) {
    private var last: Status? = null
    private var at = 0L

    fun offer(next: Status): Boolean {
        val previous = last
        val elapsed = now() - at
        val send = previous == null || changed(previous, next, elapsed) || (next.playing && elapsed >= EVERY_MS)
        if (send) {
            last = next
            at = now()
        }
        return send
    }

    /** De volgende gaat er zeker uit (nieuwe verbinding). */
    fun reset() {
        last = null
    }

    private fun changed(previous: Status, next: Status, elapsed: Long): Boolean {
        if (previous.copy(positionMs = 0) != next.copy(positionMs = 0)) return true
        val expected = previous.positionMs + if (previous.playing) elapsed else 0
        return abs(next.positionMs - expected) > JUMP_MS
    }
}
