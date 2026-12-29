package nl.nasi.app.data.media

import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlin.coroutines.coroutineContext

private const val WAIT_MS = 5_000L
private const val BUSY_MS = 500L
private const val MAX_WAIT_MS = 5 * 60_000L

/** Zo vaak wordt een foto die niet lukt geprobeerd. */
private const val MAX_TRIES = 3

/** De nieuwste foto's; de rest kan tientallen GB lezen zijn. */
private const val NEWEST = 300

/** Hoe lang er na zoveel mislukkingen achter elkaar gewacht wordt. */
internal fun backOff(failures: Int): Long = minOf(WAIT_MS shl (failures - 1).coerceIn(0, 10), MAX_WAIT_MS)

/**
 * Maakt op de achtergrond de ontbrekende miniaturen, in de volgorde van de lijst (nieuwste eerst), een
 * tegelijk. Alleen als [mayRead] dat toelaat, en niet zolang er iets voor het scherm geladen wordt ([busy]).
 * Na de eerste [newest] moet ook [mayReadRest] het toelaten.
 */
internal class PhotoWarmer<T : Any>(
    private val isDone: (T) -> Boolean,
    private val make: suspend (T) -> Unit,
    private val mayRead: () -> Boolean,
    private val busy: () -> Boolean,
    private val mayReadRest: () -> Boolean,
    private val newest: Int = NEWEST,
) {
    /** Stopt nooit vanzelf; bij uitloggen annuleren. Komt er een andere lijst, dan weer vooraan beginnen. */
    suspend fun run(photos: StateFlow<List<T>>) {
        val done = HashSet<T>()
        val tries = HashMap<T, Int>()
        var failures = 0
        while (true) {
            val list = photos.value
            var again = false
            for ((index, photo) in list.withIndex()) {
                coroutineContext.ensureActive()
                if (photos.value !== list) break
                if (photo in done) continue
                if (!isDone(photo)) {
                    // Komt er intussen een andere lijst, dan eerst de nieuwe foto's vooraan.
                    if (!waitForTurn(index >= newest) { photos.value === list }) break
                    // Intussen kan het scherm hem al gemaakt hebben.
                    if (!isDone(photo)) make(photo)
                    if (!isDone(photo)) {
                        val tried = (tries[photo] ?: 0) + 1
                        tries[photo] = tried
                        if (tried >= MAX_TRIES) done.add(photo) else again = true
                        delay(backOff(++failures))
                        continue
                    }
                    failures = 0
                }
                done.add(photo)
            }
            if (!again) photos.first { it !== list }
        }
    }

    /** Wacht tot er gelezen mag worden; onwaar als [current] onderweg niet meer geldt. */
    private suspend fun waitForTurn(rest: Boolean, current: () -> Boolean): Boolean {
        while (current()) {
            when {
                !mayRead() || (rest && !mayReadRest()) -> delay(WAIT_MS)
                busy() -> delay(BUSY_MS)
                else -> return true
            }
        }
        return false
    }
}
