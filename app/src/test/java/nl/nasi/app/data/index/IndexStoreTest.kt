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
}
