package nl.nasi.app.data.index

import kotlinx.coroutines.runBlocking
import nl.nasi.app.data.library.Library
import nl.nasi.app.data.library.TrackTags
import nl.nasi.app.data.library.buildCatalog
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Heel veel bestanden met weinig geheugen, tien per map. Los te draaien met
 * `./gradlew testDebugUnitTest --tests '*LargeCollectionTest' -Pnasi.groot=500000`.
 */
class LargeCollectionTest {
    @get:Rule val folder = TemporaryFolder()

    private val root = NasPath("eigen")
    private var listed = 0
    private val total = System.getProperty("nasi.groot")?.toIntOrNull()
    private val perTop = (total ?: 0) / 500
    /** Zoveel mappen met bestanden zijn sinds de vorige scan veranderd. */
    private var changed = 0

    /** 50 mappen met elk [perTop] mappen met 10 bestanden: 60% foto's, 24% muziek, 6% video, 10% overig. */
    private fun list(path: NasPath): List<NasEntry> {
        listed++
        val parts = if (path.isRoot) emptyList() else path.path.split('/')
        return when (parts.size) {
            0 -> (0 until 50).map { NasEntry(path.child("${kindOf(it)} $it"), true, 0, 1) }
            1 -> (0 until perTop).map {
                val modified = if (it < changed && parts[0].endsWith(" 0")) 2L else 1L
                NasEntry(path.child("Map met naam $it"), true, 0, modified)
            }
            else -> {
                val top = parts[0].substringAfterLast(' ').toInt()
                (0 until 10).map { NasEntry(path.child(nameOf(kindOf(top), it)), false, 4_000_000L + it, 1_600_000_000_000) }
            }
        }
    }

    private fun kindOf(top: Int) = when {
        top < 30 -> "Fotos"
        top < 42 -> "Muziek"
        top < 45 -> "Films"
        else -> "Documenten"
    }

    private fun nameOf(kind: String, at: Int) = when (kind) {
        "Fotos" -> "IMG_2023061${at}_14301$at.jpg"
        "Muziek" -> "0$at Een liedje met een titel.mp3"
        "Films" -> "Vakantiefilm deel $at (2019).mkv"
        else -> "Brief over iets $at.pdf"
    }

    @Test fun fitsAVeryLargeCollection() {
        assumeTrue(total != null)
        val files = perTop * 500
        val folderCount = perTop * 50 + 50
        val store = IndexStore(folder.root)
        val account = NasAccount("nas", user = "jan", password = "x")
        val scanner = MediaScanner(::list, parallel = 4)

        var index: MediaIndex? = measure("scannen") { runBlocking { scanner.scan(listOf(root)) } }
        assertEquals(files, index!!.items.size)
        assertEquals(folderCount, index!!.folders.size)
        measure("opslaan") { store.save(account, index!!) }
        println("bestand: ${folder.root.listFiles()!!.single().length() / 1_000_000} MB")
        index = null
        index = measure("laden") { store.load(account)!! }

        listed = 0
        changed = 20
        index = measure("tweede scan, 20 mappen veranderd") { runBlocking { scanner.scan(listOf(root), index) } }
        assertEquals(51 + 20, listed)
        assertEquals(files, index!!.items.size)

        val library = measure("overzicht") { Library(buildCatalog(index, emptyMap<String, TrackTags>())) }
        measure("zoekindex en zoeken") { library.search.search("liedje 4") }
        val again = measure("volledige scan met oude index in beeld") {
            runBlocking { scanner.scan(listOf(root), index, full = true) }
        }
        // Zoals de app: het nieuwe overzicht wordt gemaakt terwijl het vorige nog in beeld staat.
        val next = measure("nieuw overzicht naast het oude") {
            Library(buildCatalog(again, emptyMap<String, TrackTags>()).reusing(library.catalog))
        }
        measure("opnieuw zoeken") { next.search.search("liedje 4") }
        assertEquals(files, again.items.size)
    }

    /** Toont de tijd en wat er daarna vast in het geheugen zit. */
    private fun <T> measure(label: String, work: () -> T): T {
        val started = System.currentTimeMillis()
        val result = work()
        val millis = System.currentTimeMillis() - started
        repeat(3) { System.gc() }
        val runtime = Runtime.getRuntime()
        val used = (runtime.totalMemory() - runtime.freeMemory()) / 1_000_000
        println("$label: $millis ms, $used MB in gebruik (max ${runtime.maxMemory() / 1_000_000} MB)")
        return result
    }
}
