package nl.nasi.app.data.index

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException

private const val PUBLISH_EVERY_MS = 5_000L

/** Zonder dat iemand erop wacht: bij elke keer wordt de hele bibliotheek opnieuw geordend. */
private const val PUBLISH_REST_MS = 60_000L

/** Wanneer er gelezen mag worden: wat in beeld is ([ON_SCREEN]), of ook de rest ([ALL]). */
enum class TagPermit { NONE, ON_SCREEN, ALL }

/**
 * Leest muziekgegevens als verbetering op wat mappen en namen al zeggen: eerst wat in beeld is, de rest rustig
 * op de achtergrond, met één verbinding. Alleen nieuwe of gewijzigde bestanden.
 */
class TagIndexer(
    private val scope: CoroutineScope,
    private val store: TagStore,
    private val permit: () -> TagPermit,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
    private val pauseMs: Long = 150,
    private val read: (NasEntry) -> TrackTags,
) {
    private val current = MutableStateFlow<Map<String, TrackTags>>(emptyMap())
    val tags: StateFlow<Map<String, TrackTags>> = current.asStateFlow()

    private val known = HashMap<String, TrackTags>()
    private var wanted = LinkedHashMap<String, NasEntry>()
    private var rest = ArrayDeque<NasEntry>()
    private var owner: NasAccount? = null
    private var job: Job? = null

    /** Alle nummers die er nu zijn. */
    fun update(account: NasAccount, items: List<NasEntry>) {
        synchronized(known) {
            if (owner != account) {
                owner = account
                known.clear()
                known.putAll(store.load(account))
                current.value = HashMap(known)
            }
            rest = ArrayDeque(items.filter { it.kind == FileKind.AUDIO && missing(it) })
        }
        start()
    }

    /** Deze staan in beeld of zijn geopend: die eerst. */
    fun want(entries: List<NasEntry>) {
        // Wordt vanuit het scherm geroepen; niet wachten tot de bewaarde gegevens van schijf gelezen zijn.
        scope.launch(dispatcher) {
            synchronized(known) {
                entries.filter { it.kind == FileKind.AUDIO && missing(it) }.forEach { wanted[it.path.toUriString()] = it }
            }
            start()
        }
    }

    /** Verder waar hij gebleven was, als het nu weer mag. */
    fun resume() = start()

    suspend fun clear() {
        job?.cancelAndJoin()
        synchronized(known) {
            owner = null
            known.clear()
            wanted.clear()
            rest.clear()
            current.value = emptyMap()
            // Binnen het slot, zodat een lopende schrijfactie het bestand niet terugzet.
            store.clear()
        }
    }

    private fun missing(song: NasEntry): Boolean {
        val tag = known[song.path.toUriString()]
        return tag == null || tag.modified != song.modified || tag.size != song.size
    }

    /** Het volgende nummer, en of het in beeld is. */
    private fun next(): Pair<NasEntry, Boolean>? = synchronized(known) {
        val allowed = permit()
        if (owner == null || allowed == TagPermit.NONE) return null
        val first = wanted.keys.firstOrNull()
        if (first != null) return wanted.remove(first)!! to true
        if (allowed != TagPermit.ALL) return null
        while (rest.isNotEmpty()) {
            val song = rest.removeFirst()
            if (missing(song)) return song to false
        }
        null
    }

    @Synchronized
    private fun start() {
        if (job?.isActive == true) return
        job = scope.launch(dispatcher) {
            var publishedAt = clock()
            var changed = false
            while (isActive) {
                val (song, onScreen) = next() ?: break
                val tag = try {
                    read(song)
                } catch (error: NasException) {
                    // Verbinding weg: stoppen, later verder.
                    if (error.reason == NasException.Reason.INTERRUPTED || error.reason == NasException.Reason.UNREACHABLE) break
                    TrackTags()
                } catch (_: RuntimeException) {
                    TrackTags()
                }
                ensureActive()
                synchronized(known) { known[song.path.toUriString()] = tag.copy(modified = song.modified, size = song.size) }
                changed = true
                val screenDone = onScreen && synchronized(known) { wanted.isEmpty() }
                // Bij veel nummers kost bewaren meer; dan minder vaak. Een kleine verzameling is snel klaar.
                val every = if (onScreen || known.size < 1_000) PUBLISH_EVERY_MS else PUBLISH_REST_MS
                if (screenDone || clock() - publishedAt >= every * (1 + known.size / 10_000)) {
                    publishedAt = clock()
                    changed = false
                    publish()
                }
                if (!onScreen) delay(pauseMs)
            }
            if (changed) publish()
        }
    }

    private fun publish() {
        val (account, copy) = synchronized(known) { owner to HashMap(known) }
        synchronized(known) {
            // Intussen uitgelogd of iemand anders: niets bewaren.
            if (account == null || account != owner) return
            current.value = copy
            runCatching { store.save(account, copy) }
        }
    }
}
