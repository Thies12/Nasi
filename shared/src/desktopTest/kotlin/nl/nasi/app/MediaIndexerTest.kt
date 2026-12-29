package nl.nasi.app

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import nl.nasi.app.data.index.INDEX_VERSION
import nl.nasi.app.data.index.IndexStore
import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.atomic.AtomicLong

class MediaIndexerTest {
    @get:Rule val folder = TemporaryFolder()

    private val account = NasAccount("nas", user = "jan", password = "x", personalShare = "eigen")
    private val root = NasPath("eigen")
    private val scope = CoroutineScope(SupervisorJob())
    // Ruim na de opgeslagen index, zodat die als verouderd geldt.
    private val time = AtomicLong(100_000_000)
    private val store by lazy { IndexStore(folder.root) }

    /** Wat de indexer in beeld had bij het lezen van elke map. */
    private val seen = mutableListOf<MediaIndex?>()

    @After fun stop() = scope.cancel()

    private fun photo(name: String) = NasEntry(root.child(name), false, 1, 0)

    /** Een hoofdmap met [folders] mappen, elk met één foto. Elke map kost [millis]. */
    private fun indexer(folders: Int, millis: Long, failAt: Int = -1): MediaIndexer {
        lateinit var indexer: MediaIndexer
        var read = 0
        indexer = MediaIndexer(scope, store, time::get, Dispatchers.Unconfined, parallel = 1) {
            ScanSource(account) { path ->
                seen += indexer.index.value
                time.addAndGet(millis)
                if (read++ == failAt) throw NasException(NasException.Reason.INTERRUPTED)
                if (path.isRoot) {
                    (1..folders).map { NasEntry(root.child("m$it"), true, 0, 0) } + photo("0.jpg")
                } else {
                    listOf(NasEntry(path.child("a.jpg"), false, 1, 0))
                }
            }
        }
        return indexer
    }

    @Test fun showsFirstItemsDuringTheScan() {
        val indexer = indexer(folders = 3, millis = 2_000)
        indexer.refresh()
        assertEquals(listOf(null, 1, 2, 3), seen.map { it?.items?.size })
        assertTrue(seen.drop(1).all { it!!.partial && it.scannedAt == 0L })
        val done = indexer.index.value!!
        assertEquals(4, done.items.size)
        assertTrue(!done.partial && done.scannedAt > 0)
        assertEquals(done, store.load(account))
    }

    @Test fun publishesAtMostOncePerSecond() {
        indexer(folders = 10, millis = 250).refresh()
        val published = seen.mapNotNull { it?.items?.size }.distinct()
        assertEquals(listOf(1, 5, 9), published)
    }

    @Test fun interruptedScanKeepsAPartialIndex() {
        val indexer = indexer(folders = 5, millis = 100, failAt = 4)
        indexer.refresh()
        val stored = store.load(account)!!
        assertTrue(stored.partial)
        assertEquals(0L, stored.scannedAt)
        assertEquals(4, stored.items.size)
        assertEquals(stored, indexer.index.value)
    }

    @Test fun storedPartialIsShownAndScannedAgain() {
        store.save(account, MediaIndex(listOf(photo("oud.jpg")), partial = true))
        val indexer = indexer(folders = 2, millis = 2_000)
        indexer.load(account)
        // Wat er al stond verdwijnt niet tijdens de nieuwe scan.
        assertTrue(seen.all { index -> index!!.items.any { it.name == "oud.jpg" } })
        assertTrue(!indexer.index.value!!.partial)
        assertEquals(3, indexer.index.value!!.items.size)
    }

    @Test fun completeIndexStaysUntilTheNewOneIsDone() {
        val old = MediaIndex(listOf(photo("oud.jpg")), scannedAt = 5)
        store.save(account, old)
        val indexer = indexer(folders = 3, millis = 2_000)
        indexer.load(account)
        assertTrue(seen.isNotEmpty() && seen.all { it == old })
        assertEquals(4, indexer.index.value!!.items.size)
    }

    @Test fun savesAtMostEveryFifteenSeconds() {
        indexer(folders = 6, millis = 4_000).refresh()
        assertEquals(7, store.load(account)!!.items.size)
    }

    /** Alleen een verouderde index (ook een vroeger afgekapte) wordt helemaal opnieuw gelezen. */
    @Test fun onlyAnOutdatedIndexIsReadAgainCompletely() {
        fun readAfter(old: MediaIndex): Int {
            seen.clear()
            store.save(account, old)
            indexer(folders = 2, millis = 100).load(account)
            return seen.size
        }
        // De mappen m1 en m2 staan ongewijzigd in de vorige index: die hoeven niet opnieuw.
        val known = MediaIndex(
            scannedAt = 5,
            truncated = true,
            folders = (1..2).map { NasEntry(root.child("m$it"), true, 0, 0) },
            version = INDEX_VERSION,
        )
        assertEquals(1, readAfter(known))
        assertEquals(3, readAfter(known.copy(version = 1)))
    }

    @Test fun failedRescanKeepsTheCompleteIndex() {
        val old = MediaIndex(listOf(photo("oud.jpg")), scannedAt = 5)
        store.save(account, old)
        val indexer = indexer(folders = 3, millis = 100, failAt = 2)
        indexer.load(account)
        assertEquals(old, indexer.index.value)
        assertEquals(old, store.load(account))
        assertEquals(3, seen.size)
    }
}
