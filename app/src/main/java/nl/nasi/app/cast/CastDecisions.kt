package nl.nasi.app.cast

import kotlinx.coroutines.CancellationException
import nl.nasi.app.data.nas.NasEntry

/** Muziek die gekozen is terwijl de verbinding nog gemaakt werd. */
data class MusicRequest(val songs: List<NasEntry>, val start: Int, val positionMs: Long, val shuffle: Boolean)

private const val END_MARGIN_MS = 1_000L

/**
 * Waar de tv verder moet met muziek die op de telefoon klaarstaat (spelend, ladend of op pauze);
 * null als er niets klaarstaat. Stond het nummer aan het einde, dan opnieuw vanaf het begin.
 */
fun moveOverAt(hasSong: Boolean, positionMs: Long, durationMs: Long): Long? = when {
    !hasSong -> null
    durationMs > 0 && positionMs >= durationMs - END_MARGIN_MS -> 0
    else -> positionMs.coerceAtLeast(0)
}

enum class LoadStep { DONE, RETRY, GIVE_UP }

/** Wat na het wachten op de tv: klaar, nog één keer sturen, of melden dat het niet lukt. */
fun afterLoad(seen: Boolean, attempt: Int): LoadStep = when {
    seen -> LoadStep.DONE
    attempt < 2 -> LoadStep.RETRY
    else -> LoadStep.GIVE_UP
}

/** Laat de tv zien dat deze opdracht aankwam? [ids] is wat de tv meldt, [sent] wat wij stuurden. */
fun loadSeen(ids: List<String>, sent: Set<String>, busy: Boolean): Boolean = busy || ids.any { it in sent }

/** null als [block] mislukt. Afbreken (er is iets anders gekozen) is geen fout en gaat gewoon door. */
suspend fun <T> orNullOnError(block: suspend () -> T): T? = try {
    block()
} catch (stopped: CancellationException) {
    throw stopped
} catch (_: Exception) {
    null
}
