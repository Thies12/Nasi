package nl.nasi.app.data.index

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaScannerTest {
    private val root = NasPath("s")
    private fun folder(parent: NasPath, name: String) = NasEntry(parent.child(name), true, 0, 0)
    private fun file(parent: NasPath, name: String) = NasEntry(parent.child(name), false, 1, 0)

    private fun scan(limits: ScanLimits = ScanLimits(), list: (NasPath) -> List<NasEntry>) =
        runBlocking { MediaScanner(list, limits, clock = { 42 }, parallel = 1).scan(listOf(root)) }

    @Test fun goesBreadthFirstAndKeepsFilesAndFolders() {
        val index = scan { path ->
            when (path.path) {
                "" -> listOf(folder(path, "a"), file(path, "1.jpg"), file(path, "x.txt"))
                "a" -> listOf(file(path, "2.mp4"), file(path, "3.mp3"))
                else -> emptyList()
            }
        }
        assertEquals(listOf("1.jpg", "x.txt", "2.mp4", "3.mp3"), index.items.map { it.name })
        assertEquals(listOf("a"), index.folders.map { it.name })
        assertEquals(42L, index.scannedAt)
        assertFalse(index.truncated)
    }

    @Test fun stopsAtDepthLimitAndReportsIt() {
        val visited = mutableListOf<NasPath>()
        val index = scan { path ->
            visited += path
            listOf(folder(path, "d"))
        }
        assertEquals(41, visited.size)
        assertTrue(index.truncated)
    }

    @Test fun skipsTooLongPaths() {
        val index = scan(ScanLimits(maxPath = 5)) { path -> listOf(folder(path, "abc")) }
        assertEquals(2, index.folders.size)
        assertTrue(index.truncated)
    }

    @Test fun hasNoLimitOnTheNumberOfFiles() {
        val index = scan { path -> (1..120_000).map { file(path, "$it.jpg") } }
        assertEquals(120_000, index.items.size)
        assertFalse(index.truncated)
    }

    /** Te diep is geen reden om de volgende keer alles opnieuw te lezen. */
    @Test fun reusesLeafFoldersAfterStoppingAtDepth() {
        val visited = mutableListOf<String>()
        val list = { path: NasPath ->
            visited += path.path
            when (path.path) {
                "" -> listOf(folder(path, "blad"), folder(path, "diep"))
                "blad" -> listOf(file(path, "1.jpg"))
                else -> listOf(folder(path, "d"))
            }
        }
        fun run(earlier: MediaIndex?) = runBlocking {
            visited.clear()
            MediaScanner(list, ScanLimits(maxDepth = 2), parallel = 1).scan(listOf(root), earlier)
        }
        val first = run(null)
        val second = run(first)
        assertEquals(listOf("", "diep", "diep/d"), visited)
        assertEquals(first.items, second.items)
        assertTrue(second.truncated)
    }

    @Test fun fullScanReadsEverythingButKeepsTheSameObjects() {
        var calls = 0
        val list = { path: NasPath ->
            calls++
            if (path.isRoot) listOf(folder(path, "blad")) else listOf(file(path, "1.jpg"))
        }
        val scanner = MediaScanner(list, parallel = 1)
        val first = runBlocking { scanner.scan(listOf(root)) }
        val second = runBlocking { scanner.scan(listOf(root), first, full = true) }
        assertEquals(4, calls)
        assertSame(first.items.single(), second.items.single())
    }

    @Test fun skipsFoldersWithoutAccess() {
        val index = scan { path ->
            when (path.path) {
                "" -> listOf(folder(path, "dicht"), folder(path, "open"))
                "dicht" -> throw NasException(NasException.Reason.NO_ACCESS)
                else -> listOf(file(path, "1.jpg"))
            }
        }
        assertEquals(1, index.items.size)
    }

    @Test fun otherErrorsStopTheScan() {
        assertThrows(NasException::class.java) {
            scan { throw NasException(NasException.Reason.INTERRUPTED) }
        }
    }

    @Test fun takesRootsInTurns() {
        val visited = mutableListOf<String>()
        runBlocking {
            MediaScanner(parallel = 1, list = { path ->
                visited += "${path.share}/${path.path}"
                if (path.isRoot && path.share == "eigen") listOf(folder(path, "a"), folder(path, "b")) else emptyList()
            }).scan(listOf(NasPath("eigen"), NasPath("samen")))
        }
        assertEquals(listOf("eigen/", "samen/", "eigen/a", "eigen/b"), visited)
    }

    @Test fun focusedFolderGoesFirst() {
        val visited = mutableListOf<String>()
        runBlocking {
            MediaScanner(parallel = 1, focus = { root.child("c") }, list = { path ->
                visited += path.path
                if (path.isRoot) listOf(folder(path, "a"), folder(path, "b"), folder(path, "c")) else emptyList()
            }).scan(listOf(root))
        }
        assertEquals(listOf("", "c", "a", "b"), visited)
    }

    @Test fun listsSeveralFoldersAtOnce() {
        val now = java.util.concurrent.atomic.AtomicInteger()
        var most = 0
        runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            MediaScanner({ path ->
                val busy = now.incrementAndGet()
                synchronized(now) { most = maxOf(most, busy) }
                Thread.sleep(20)
                now.decrementAndGet()
                if (path.isRoot) (1..12).map { folder(path, "m$it") } else emptyList()
            }).scan(listOf(root))
        }
        assertEquals(4, most)
    }

    @Test fun repeatScanSkipsUnchangedLeafFolders() {
        var changed = false
        val visited = mutableListOf<String>()
        val list = { path: NasPath ->
            visited += path.path
            when (path.path) {
                "" -> listOf(folder(path, "diep"), NasEntry(path.child("blad"), true, 0, if (changed) 2L else 1L))
                "diep" -> listOf(folder(path, "onder"))
                else -> listOf(file(path, "1.jpg"))
            }
        }
        fun run(earlier: MediaIndex?) = runBlocking {
            visited.clear()
            MediaScanner(list, parallel = 1).scan(listOf(root), earlier)
        }
        val first = run(null)
        assertEquals(listOf("", "diep", "blad", "diep/onder"), visited)
        // Alleen mappen met submappen opnieuw; de rest komt uit de vorige keer.
        val second = run(first)
        assertEquals(listOf("", "diep"), visited)
        assertEquals(first.items.toSet(), second.items.toSet())
        changed = true
        run(second)
        assertEquals(listOf("", "diep", "blad"), visited)
    }

    @Test fun canBeCancelled() = runBlocking {
        var calls = 0
        var cancelled = false
        lateinit var job: kotlinx.coroutines.Job
        job = launch {
            val scanner = MediaScanner(parallel = 1, list = { path ->
                calls++
                if (calls == 3) job.cancel()
                listOf(folder(path, "a"), folder(path, "b"))
            })
            try {
                scanner.scan(listOf(root))
            } catch (error: CancellationException) {
                cancelled = true
                throw error
            }
        }
        job.join()
        assertTrue(cancelled)
        assertEquals(3, calls)
    }
}
