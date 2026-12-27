package nl.nasi.app.data.index

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaScannerTest {
    private val root = NasPath("s")
    private fun folder(parent: NasPath, name: String) = NasEntry(parent.child(name), true, 0, 0)
    private fun file(parent: NasPath, name: String) = NasEntry(parent.child(name), false, 1, 0)

    private fun scan(limits: ScanLimits = ScanLimits(), list: (NasPath) -> List<NasEntry>) =
        runBlocking { MediaScanner(list, limits, clock = { 42 }).scan(listOf(root)) }

    @Test fun goesBreadthFirstAndKeepsOnlyMedia() {
        val index = scan { path ->
            when (path.path) {
                "" -> listOf(folder(path, "a"), file(path, "1.jpg"), file(path, "x.txt"))
                "a" -> listOf(file(path, "2.mp4"), file(path, "3.mp3"))
                else -> emptyList()
            }
        }
        assertEquals(listOf("1.jpg", "2.mp4", "3.mp3"), index.items.map { it.name })
        assertEquals(42L, index.scannedAt)
        assertFalse(index.truncated)
    }

    @Test fun stopsAtDepthLimit() {
        val visited = mutableListOf<NasPath>()
        val index = scan { path ->
            visited += path
            listOf(folder(path, "d"))
        }
        assertEquals(11, visited.size)
        assertTrue(index.truncated)
    }

    @Test fun stopsAtItemLimit() {
        val index = scan(ScanLimits(maxItems = 3)) { path -> (1..10).map { file(path, "$it.jpg") } }
        assertEquals(3, index.items.size)
        assertTrue(index.truncated)
    }

    @Test fun stopsAtFolderLimit() {
        var calls = 0
        val index = scan(ScanLimits(maxFolders = 5)) { path ->
            calls++
            listOf(folder(path, "a"), folder(path, "b"))
        }
        assertEquals(5, calls)
        assertTrue(index.truncated)
    }

    @Test fun defaultLimits() {
        assertEquals(ScanLimits(10, 20_000, 3_000), ScanLimits())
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

    @Test fun canBeCancelled() = runBlocking {
        var calls = 0
        var cancelled = false
        lateinit var job: kotlinx.coroutines.Job
        job = launch {
            val scanner = MediaScanner({ path ->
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
