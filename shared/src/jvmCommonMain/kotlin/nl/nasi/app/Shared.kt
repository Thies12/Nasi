package nl.nasi.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import nl.nasi.app.data.index.TagIndexer
import nl.nasi.app.data.library.Library
import nl.nasi.app.data.library.buildCatalog
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.settings.KindStore

// Wat telefoon en Windows hetzelfde doen.

private const val PUBLISH_EVERY_MS = 2_000L

/**
 * De index geordend voor bladeren en zoeken. Hooguit eens per twee seconden, en alleen bij verschil; een
 * eigen keuze voor films of thuisvideo's telt meteen.
 */
fun libraryFlow(scope: CoroutineScope, mediaIndex: MediaIndexer, tags: TagIndexer, kinds: KindStore): StateFlow<Library> =
    combine(mediaIndex.index, tags.tags) { index, known -> index to known }
        .distinctUntilChanged { old, new ->
            old.first?.items == new.first?.items && old.first?.folders == new.first?.folders && old.second == new.second
        }
        .conflate()
        .transform {
            emit(it)
            // Zonder index (opstarten, uitloggen) niet wachten op de volgende.
            if (it.first != null) delay(PUBLISH_EVERY_MS)
        }
        .combine(kinds.choices) { found, chosen -> found to chosen }
        .conflate()
        .scan(Library()) { previous, (found, chosen) ->
            val (index, known) = found
            Library(buildCatalog(index, known, chosen).reusing(previous.catalog))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, Library())

/** Eén werkende gedeelde map is genoeg. */
fun verifyLogin(candidate: NasClient) {
    candidate.testLogin()
    val account = candidate.account
    try {
        candidate.checkShare(account.personalShare)
    } catch (error: NasException) {
        if (account.sharedShare.isBlank()) throw error
        runCatching { candidate.checkShare(account.sharedShare) }.getOrElse { throw error }
    }
}
