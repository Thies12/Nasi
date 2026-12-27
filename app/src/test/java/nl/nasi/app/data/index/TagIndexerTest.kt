package nl.nasi.app.data.index

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TagIndexerTest {
    @get:Rule val folder = TemporaryFolder()

    private val account = NasAccount("nas", user = "jan", password = "x", personalShare = "eigen")
    private val reads = mutableListOf<String>()
    private var permit = TagPermit.ALL

    private fun song(name: String, modified: Long = 1) = NasEntry(NasPath("eigen", name), false, 5, modified)

    private fun indexer() = TagIndexer(
        CoroutineScope(SupervisorJob()), TagStore(folder.root), { permit }, Dispatchers.Unconfined, pauseMs = 0,
    ) {
        reads += it.name
        TrackTags(title = "T ${it.name}")
    }

    @Test fun readsOnlyNewAndChangedFilesAndKeepsThem() {
        indexer().update(account, listOf(song("a.mp3"), song("b.mp3")))
        assertEquals(listOf("a.mp3", "b.mp3"), reads)
        reads.clear()
        val again = indexer()
        again.update(account, listOf(song("a.mp3"), song("b.mp3", modified = 2), song("c.mp3")))
        assertEquals(listOf("b.mp3", "c.mp3"), reads)
        assertEquals("T a.mp3", again.tags.value.getValue(song("a.mp3").path.toUriString()).title)
    }

    @Test fun onlyReadsWhatIsOnScreenWhenBusyAndNothingInBatterySaver() {
        permit = TagPermit.ON_SCREEN
        val indexer = indexer()
        indexer.update(account, listOf(song("a.mp3"), song("b.mp3")))
        assertEquals(emptyList<String>(), reads)
        indexer.want(listOf(song("b.mp3")))
        assertEquals(listOf("b.mp3"), reads)
        permit = TagPermit.NONE
        indexer.want(listOf(song("a.mp3")))
        indexer.resume()
        assertEquals(listOf("b.mp3"), reads)
    }

    @Test fun clearRemovesEverything() = runBlocking {
        val indexer = indexer()
        indexer.update(account, listOf(song("a.mp3")))
        indexer.clear()
        assertEquals(emptyMap<String, TrackTags>(), indexer.tags.value)
        assertEquals(emptyMap<String, TrackTags>(), TagStore(folder.root).load(account))
    }
}
