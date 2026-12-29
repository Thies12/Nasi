package nl.nasi.app.ui.files

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.browse.Sort
import org.junit.Assert.assertEquals
import org.junit.Test

class FileListTest {
    private fun file(path: String, modified: Long = 1) = NasEntry(NasPath("s", path), false, 1, modified)

    private fun items(files: List<NasEntry>, query: String = "", sort: Sort = Sort.NAME) =
        fileList(files, query, sort, emptyList(), null).flatMap { it.items }

    @Test fun filtersOnAllWordsOfTheName() {
        val files = listOf(file("a/Brief aan Café.pdf"), file("a/Brief.pdf"))
        assertEquals(listOf("Brief aan Café.pdf"), items(files, "cafe brief").map { it.title })
        assertEquals(2, items(files, " ").size)
    }

    @Test fun theFolderOnlyShowsWhenItTellsSomething() {
        assertEquals(listOf(null, null), items(listOf(file("a/x.pdf"), file("a/y.pdf"))).map { it.subtitle })
        assertEquals(listOf("a", "b"), items(listOf(file("a/x.pdf"), file("b/y.pdf"))).map { it.subtitle })
    }

    @Test fun newestFirst() {
        val files = listOf(file("oud.pdf", 1), file("nieuw.pdf", 2))
        assertEquals(listOf("nieuw.pdf", "oud.pdf"), items(files, sort = Sort.ADDED).map { it.title })
    }

    @Test fun countsUseADot() {
        assertEquals("3.440", grouped(3440))
    }
}
