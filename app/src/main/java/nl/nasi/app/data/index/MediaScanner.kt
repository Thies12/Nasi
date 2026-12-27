package nl.nasi.app.data.index

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath

private const val SLOW_MS = 1_500L
private const val VERY_SLOW_MS = 4_000L

/**
 * Leest alleen mapinhoud (naam, grootte, datum), een paar mappen tegelijk, en opent nooit een bestand.
 * Roep aan op een IO-dispatcher: [list] blokkeert.
 */
class MediaScanner(
    private val list: (NasPath) -> List<NasEntry>,
    private val limits: ScanLimits = ScanLimits(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val parallel: Int = 4,
    /** De map waar nu naar gekeken wordt; die en wat eronder zit gaan voor. */
    private val focus: () -> NasPath? = { null },
) {
    private class Todo(val folder: NasPath, val depth: Int, val modified: Long?)
    private class Result(val todo: Todo, val entries: List<NasEntry>, val millis: Long)

    /** Wat de vorige volledige scan vond, om mappen zonder wijziging over te slaan. */
    private class Previous(index: MediaIndex) {
        val files = index.items.groupBy { it.path.parent }
        val modified = index.folders.associate { it.path to it.modified }
        val withSubfolders = index.folders.mapTo(HashSet()) { it.path.parent }

        /** Alleen een map zonder submappen: diepere wijzigingen zie je niet aan de datum van de map zelf. */
        fun unchanged(todo: Todo): List<NasEntry>? {
            if (todo.modified == null || todo.folder in withSubfolders) return null
            if (modified[todo.folder] != todo.modified) return null
            return files[todo.folder].orEmpty()
        }
    }

    /**
     * De mappen van elke [roots] komen om de beurt aan bod. [onProgress] krijgt na elke map ook wat er tot dan
     * toe gevonden is (alleen geldig tijdens de aanroep). Met [earlier] worden ongewijzigde mappen niet opnieuw
     * opgevraagd.
     */
    suspend fun scan(
        roots: List<NasPath>,
        earlier: MediaIndex? = null,
        onProgress: (ScanProgress, List<NasEntry>, List<NasEntry>) -> Unit = { _, _, _ -> },
    ): MediaIndex = coroutineScope {
        val previous = earlier?.let(::Previous)
        val queues = roots.map { ArrayDeque(listOf(Todo(it, 0, null))) }
        val items = ArrayList<NasEntry>()
        val found = ArrayList<NasEntry>()
        val results = Channel<Result>(Channel.UNLIMITED)
        var media = 0
        var other = 0
        var folders = 0
        var listed = 0
        var turn = 0
        var running = 0
        var limit = parallel
        var truncated = false

        fun take(): Todo {
            focus()?.let { wanted ->
                for (queue in queues) {
                    val at = queue.indexOfFirst { inside(it.folder, wanted) }
                    if (at >= 0) return queue.removeAt(at)
                }
            }
            while (queues[turn % queues.size].isEmpty()) turn++
            return queues[turn++ % queues.size].removeFirst()
        }

        fun add(todo: Todo, entries: List<NasEntry>) {
            for (entry in entries) {
                if (entry.isFolder) {
                    found.add(entry)
                    if (todo.depth < limits.maxDepth) {
                        queues[roots.indexOfFirst { it.share == entry.path.share }.coerceAtLeast(0)]
                            .add(Todo(entry.path, todo.depth + 1, entry.modified))
                    } else {
                        truncated = true
                    }
                } else if (entry.kind.isMedia) {
                    if (media++ < limits.maxItems) items.add(entry) else truncated = true
                } else {
                    if (other++ < limits.maxOther) items.add(entry) else truncated = true
                }
            }
        }

        while (true) {
            while (running < limit && queues.any { it.isNotEmpty() }) {
                if (folders >= limits.maxFolders || media >= limits.maxItems) {
                    truncated = true
                    queues.forEach { it.clear() }
                    break
                }
                val todo = take()
                folders++
                val kept = previous?.unchanged(todo)
                if (kept != null) {
                    add(todo, kept)
                    continue
                }
                running++
                listed++
                launch {
                    val started = clock()
                    val entries = listOrSkip(todo.folder)
                    results.send(Result(todo, entries, clock() - started))
                }
            }
            if (running == 0) break
            val result = results.receive()
            running--
            // Een trage NAS krijgt minder vragen tegelijk.
            limit = when {
                result.millis > VERY_SLOW_MS -> 1
                result.millis > SLOW_MS -> minOf(2, parallel)
                else -> parallel
            }
            add(result.todo, result.entries)
            onProgress(ScanProgress(folders, items.size, result.todo.folder.name, listed), items, found)
        }
        onProgress(ScanProgress(folders, items.size, "", listed), items, found)
        MediaIndex(items, clock(), truncated, folders = found, version = INDEX_VERSION)
    }

    private fun inside(folder: NasPath, wanted: NasPath): Boolean =
        folder.share == wanted.share &&
            (wanted.isRoot || folder.path == wanted.path || folder.path.startsWith(wanted.path + "/"))

    private fun listOrSkip(folder: NasPath): List<NasEntry> = try {
        list(folder)
    } catch (error: NasException) {
        if (error.reason !in SKIPPABLE) throw error
        emptyList()
    }

    private companion object {
        val SKIPPABLE = setOf(
            NasException.Reason.NO_ACCESS,
            NasException.Reason.NOT_FOUND,
            NasException.Reason.SHARE_MISSING,
        )
    }
}
