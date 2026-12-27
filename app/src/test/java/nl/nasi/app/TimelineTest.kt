package nl.nasi.app

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.library.buildCatalog
import nl.nasi.app.data.library.inShare
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.browse.photoSections
import nl.nasi.app.ui.common.Origin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineTest {
    private fun photo(share: String, name: String, modified: Long) =
        NasEntry(NasPath(share, name), false, 1, modified)

    /** Wat de viewer doorbladert (catalog.photos per map) is precies wat de tijdlijn laat zien. */
    @Test fun viewerOrderEqualsTimelineOrder() {
        val items = listOf(
            photo("eigen", "oud.jpg", 1_000),
            photo("eigen", "IMG_20240312_101500.jpg", 5),
            photo("samen", "IMG_20260101_090000.jpg", 7),
            photo("eigen", "a/IMG_20240301_080000.jpg", 9),
            photo("samen", "nieuw.jpg", 1_900_000_000_000),
        )
        val catalog = buildCatalog(MediaIndex(items), emptyMap())
        for (share in listOf(null, "eigen", "samen")) {
            val viewer = catalog.photos.inShare(share).map { it.entry }
            val shown = photoSections(catalog.photos.inShare(share), Origin.PHOTOS_ALL)
                .flatMap { section -> section.items.map { it.cover } }
            assertEquals(viewer, shown)
        }
        assertEquals(
            listOf("nieuw.jpg", "IMG_20260101_090000.jpg", "IMG_20240312_101500.jpg", "IMG_20240301_080000.jpg", "oud.jpg"),
            catalog.photos.map { it.entry.name },
        )
        assertEquals(
            listOf("Maart 2030", "Januari 2026", "Maart 2024", "Januari 1970"),
            photoSections(catalog.photos, Origin.PHOTOS_ALL).map { it.header },
        )
    }

    @Test fun buildsATimelineOfTwentyThousandPhotosQuickly() {
        val photos = (0 until 20_000).map {
            photo("eigen", "Fotos/IMG_20${20 + it % 6}0${1 + it % 9}1${it % 10}_10${10 + it % 50}00_$it.jpg", it.toLong())
        }
        val started = System.nanoTime()
        val sections = photoSections(buildCatalog(MediaIndex(photos), emptyMap()).photos, Origin.PHOTOS_ALL)
        val took = (System.nanoTime() - started) / 1_000_000
        println("tijdlijn van 20 000 foto's: $took ms")
        assertEquals(20_000, sections.sumOf { it.items.size })
        assertTrue("$took ms", took < 3_000)
    }
}
