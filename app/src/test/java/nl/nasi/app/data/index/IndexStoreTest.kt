package nl.nasi.app.data.index

import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class IndexStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val jan = NasAccount("nas", user = "jan", password = "x")
    private val index = MediaIndex(listOf(NasEntry(NasPath("s", "a.jpg"), false, 5, 6)), 7)

    @Test fun savesPerAccountAndClears() {
        val store = IndexStore(folder.root)
        assertNull(store.load(jan))
        store.save(jan, index)
        store.save(jan, index)
        assertEquals(index, store.load(jan))
        assertNull(store.load(jan.copy(user = "piet")))
        assertEquals(1, folder.root.listFiles()!!.size)
        store.clear()
        assertNull(store.load(jan))
    }

    /** Een index van 1.0 heeft geen mappen en geen versie: hij laadt, en is als oud te herkennen. */
    @Test fun loadsTheIndexOfAnOlderVersion() {
        val store = IndexStore(folder.root)
        store.save(jan, index)
        val file = folder.root.listFiles()!!.single()
        file.writeText(
            """{"items":[{"path":{"share":"s","path":"a.jpg"},"isFolder":false,"size":5,"modified":6}],"scannedAt":7}""",
        )
        val old = store.load(jan)!!
        assertEquals(1, old.version)
        assertEquals(index.items, old.items)
    }

    @Test fun replacesOneFolderAndForgetsRemovedSubfolders() {
        fun file(path: String) = NasEntry(NasPath("s", path), false, 1, 0)
        fun dir(path: String) = NasEntry(NasPath("s", path), true, 0, 0)
        val before = MediaIndex(
            listOf(file("a/1"), file("a/weg/2"), file("a/blijft/3"), file("ab/4")),
            folders = listOf(dir("a"), dir("a/weg"), dir("a/blijft"), dir("ab")),
        )
        val after = before.withFolder(NasPath("s", "a"), listOf(dir("a/blijft"), file("a/nieuw")))
        assertEquals(setOf("a/blijft/3", "ab/4", "a/nieuw"), after.items.map { it.path.path }.toSet())
        assertEquals(setOf("a", "ab", "a/blijft"), after.folders.map { it.path.path }.toSet())
    }
}
