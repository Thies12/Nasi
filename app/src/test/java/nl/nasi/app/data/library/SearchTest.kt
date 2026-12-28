package nl.nasi.app.data.library

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {
    private fun doc(title: String, folder: String = "", recency: Long = 0) =
        SearchDoc(ResultType.DOCUMENT, title, NasPath("s", folder), recency, title)

    private fun SearchIndex.titles(query: String, within: NasPath? = null) = search(query, within).map { it.title }

    @Test fun ranksExactPrefixWordStartContains() {
        val index = SearchIndex(listOf(doc("Overzee"), doc("Aan zee"), doc("Zeehond"), doc("Zee"), doc("Foto", "zee")))
        assertEquals(listOf("Zee", "Zeehond", "Aan zee", "Overzee", "Foto"), index.titles("zee"))
    }

    @Test fun newestWinsWithinTheSameRank() {
        val index = SearchIndex(listOf(doc("Zee oud", recency = 1), doc("Zee nieuw", recency = 2)))
        assertEquals(listOf("Zee nieuw", "Zee oud"), index.titles("zee"))
    }

    @Test fun matchesAccentsAnyOrderAndFolderNames() {
        val index = SearchIndex(listOf(doc("Café de nuit", "Muziek/Zoë")))
        assertEquals(1, index.search("NUIT cafe").size)
        assertEquals(1, index.search("zoe nuit").size)
        assertEquals(0, index.search("dag").size)
        assertEquals(0, index.search("  ").size)
    }

    @Test fun allowsOneTypoForLongWordsOnly() {
        val index = SearchIndex(listOf(doc("Vuurtoren"), doc("Zee")))
        listOf("vuurtorn", "vuurtoern", "vuurtporen", "vuurtooren", "vuurtoeen").forEach {
            assertEquals(it, listOf("Vuurtoren"), index.titles(it))
        }
        assertEquals(emptyList<String>(), index.titles("zeq"))
        assertEquals(emptyList<String>(), index.titles("vaartaren"))
    }

    @Test fun searchesInsideOneFolder() {
        val index = SearchIndex(listOf(doc("een", "a"), doc("twee", "a/b"), doc("drie", "ab")))
        assertEquals(setOf("een", "twee"), index.search("e", NasPath("s", "a")).map { it.title }.toSet())
    }

    /** 20 000 dingen: de tijden en het geheugen staan in de testuitvoer. */
    @Test fun staysQuickWithManyItems() {
        val time = 1_700_000_000_000
        val items = ArrayList<NasEntry>(20_000)
        fun add(path: String) = items.add(NasEntry(NasPath("s", path), false, 1, time))
        repeat(6_000) { add("Muziek/Band ${it % 200}/Plaat ${it % 600}/${it % 12 + 1} Liedje nummer $it.mp3") }
        repeat(2_000) { add("Films/Een lange filmtitel $it (2001).mp4") }
        repeat(1_000) { add("Series/Serie ${it % 20}/Seizoen ${it % 3 + 1}/${it % 20 + 1} Aflevering $it.mp4") }
        repeat(9_000) { add("Fotos/${2020 + it % 5}/IMG_2024031${it % 10}_1015$it.jpg") }
        repeat(2_000) { add("Documenten/Map ${it % 50}/Brief aan de gemeente $it.pdf") }
        val runtime = Runtime.getRuntime()
        fun used(): Long {
            repeat(3) { System.gc() }
            return runtime.totalMemory() - runtime.freeMemory()
        }
        val before = used()
        var started = System.nanoTime()
        val catalog = buildCatalog(MediaIndex(items), emptyMap())
        val index = searchIndexOf(catalog)
        val built = (System.nanoTime() - started) / 1_000_000
        index.search("warmlopen")
        val memory = (used() - before) / 1_000_000
        var slowest = 0L
        for (query in listOf("l", "liedje", "brief gemeente", "filmtitel 1999", "aflevring", "xyzzyq")) {
            started = System.nanoTime()
            val found = index.search(query).size
            val took = (System.nanoTime() - started) / 1_000_000
            println("zoeken '$query': $found treffers in $took ms")
            slowest = maxOf(slowest, took)
        }
        println("opbouwen: $built ms, geheugen: $memory MB, ${index.docs.count()} dingen")
        assertTrue("$slowest ms", slowest < 500)
        assertTrue("$memory MB", memory < 100)
    }
}
