package nl.nasi.app.data.index

import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class IndexStoreTest {
    @get:Rule val folder = TemporaryFolder()
    private val photo = """{"path":{"share":"s","path":"a.jpg"},"isFolder":false,"size":5,"modified":6}"""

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
        writeJson(store, """{"items":[$photo],"scannedAt":7}""")
        val old = store.load(jan)!!
        assertEquals(1, old.version)
        assertEquals(index.items, old.items)
    }

    @Test fun convertsTheOldJsonFileOnce() {
        val store = IndexStore(folder.root)
        writeJson(store, """{"items":[$photo],"scannedAt":7,"version":2}""")
        assertEquals(2, store.load(jan)!!.version)
        assertTrue(folder.root.listFiles()!!.single().name.endsWith(".bin"))
        assertEquals(index.copy(version = 2), store.load(jan))
    }

    /** Toen ontbrak er van alles: in beeld houden, maar een keer alles opnieuw lezen. */
    @Test fun anOldTruncatedIndexCountsAsOutdated() {
        val store = IndexStore(folder.root)
        writeJson(store, """{"items":[$photo],"truncated":true,"version":2}""")
        assertEquals(1, store.load(jan)!!.version)
        assertEquals(1, store.load(jan)!!.items.size)
    }

    @Test fun keepsEverythingThereAndBack() {
        fun entry(share: String, path: String, isFolder: Boolean = false) =
            NasEntry(NasPath(share, path), isFolder, 3_000_000_000, 1_700_000_000_123)
        val store = IndexStore(folder.root)
        val full = MediaIndex(
            listOf(entry("s", "1.jpg"), entry("s", "a/b/é.jpg"), entry("s", "a/b/2.jpg"), entry("t", "a/b/3.jpg")),
            scannedAt = 9,
            truncated = true,
            partial = true,
            folders = listOf(entry("s", "a", true), entry("s", "a/b", true), entry("t", "", true)),
            version = INDEX_VERSION,
        )
        store.save(jan, full)
        assertEquals(full, store.load(jan))
    }

    /** Het bestand staat waar versie 1.x het neerzette. */
    private fun writeJson(store: IndexStore, text: String) {
        store.save(jan, index)
        val saved = folder.root.listFiles()!!.single()
        File(folder.root, saved.nameWithoutExtension + ".json").writeText(text)
        saved.delete()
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
