package nl.nasi.app.data.library

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Test

class KindTargetTest {
    private fun file(path: String) = NasEntry(NasPath("s", path), false, 10, 1_000)

    private val paths = listOf(
        "Films/Anker.mp4", "Films/Boot.mp4", "Films/Doos/a.mp4", "Films/Doos/b.mp4",
        "Buren/Seizoen 1/01 Start.mp4", "Buren/Seizoen 2/01 Terug.mp4",
    )

    private fun catalog(choices: Map<NasPath, VideoKind> = emptyMap()) =
        buildCatalog(MediaIndex(paths.map(::file)), emptyMap(), choices)

    private fun target(vararg videos: String) = kindTarget(catalog(), videos.map(::file))

    @Test fun aFilmDirectlyInTheFilmFolderMovesAlone() {
        assertEquals(KindTarget(listOf(NasPath("s", "Films/Anker.mp4")), 0), target("Films/Anker.mp4"))
    }

    @Test fun otherwiseTheWholeFolderMoves() {
        assertEquals(KindTarget(listOf(NasPath("s", "Films/Doos")), 1), target("Films/Doos/a.mp4"))
    }

    @Test fun aSeriesMovesItsOwnFolderAboveTheSeasons() {
        val episodes = arrayOf("Buren/Seizoen 1/01 Start.mp4", "Buren/Seizoen 2/01 Terug.mp4")
        assertEquals(KindTarget(listOf(NasPath("s", "Buren")), 0), target(*episodes))
    }

    @Test fun aChoiceForOneFileMovesOnlyThatFileAndBack() {
        val path = NasPath("s", "Films/Anker.mp4")
        val home = catalog(mapOf(path to VideoKind.HOME))
        assertEquals(listOf("Anker.mp4"), home.homeVideos.map { it.entry.name })
        assertEquals(listOf("Boot.mp4", "a.mp4", "b.mp4"), home.films.map { it.entry.name })
        // Ook buiten een filmmap blijft het bij dat bestand, en het bestand gaat voor de map.
        val inside = NasPath("s", "Films/Doos/a.mp4")
        assertEquals(listOf(inside), kindTarget(catalog(), listOf(file(inside.path)), setOf(inside)).paths)
        val mixed = catalog(mapOf(NasPath("s", "Films/Doos") to VideoKind.HOME, inside to VideoKind.FILM))
        assertEquals(listOf("b.mp4"), mixed.homeVideos.map { it.entry.name })
    }
}
