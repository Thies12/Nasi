package nl.nasi.app

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.library.timeline
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.browse.photoItem
import nl.nasi.app.ui.start.Hero
import nl.nasi.app.ui.start.Shelf
import nl.nasi.app.ui.start.StartContent
import nl.nasi.app.ui.start.StartStabilizer
import org.junit.Assert.assertEquals
import org.junit.Test

class StartStabilizerTest {
    private fun entry(name: String) = NasEntry(NasPath("s", name), false, 1, 0)
    private fun content(vararg names: String) = StartContent(
        Hero(entry(names[0]), names[0], "Nieuwe foto"),
        emptyList(),
        listOf(Shelf("Nieuwe foto's", names.map { photoItem(timeline(listOf(entry(it))).single()) }, "photos")),
    )

    @Test fun keepsHeroAndOrderWhileScanning() {
        val stable = StartStabilizer()
        stable.apply(content("b.jpg", "a.jpg"), partial = true)
        val next = stable.apply(content("c.jpg", "b.jpg", "a.jpg"), partial = true)
        assertEquals("b.jpg", next.hero!!.entry.name)
        assertEquals(listOf("b", "a", "c"), next.shelves[0].items.map { it.title })
        val done = stable.apply(content("c.jpg", "b.jpg", "a.jpg"), partial = false)
        assertEquals("c.jpg", done.hero!!.entry.name)
    }
}
