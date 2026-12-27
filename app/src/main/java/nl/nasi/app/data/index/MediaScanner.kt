package nl.nasi.app.data.index

import kotlinx.coroutines.ensureActive
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import kotlin.coroutines.coroutineContext

/** Loopt de mappen breedte-eerst door. Roep aan op een IO-dispatcher: [list] blokkeert. */
class MediaScanner(
    private val list: (NasPath) -> List<NasEntry>,
    private val limits: ScanLimits = ScanLimits(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun scan(roots: List<NasPath>, onProgress: (ScanProgress) -> Unit = {}): MediaIndex {
        val queue = ArrayDeque(roots.map { it to 0 })
        val items = ArrayList<NasEntry>()
        var folders = 0
        var truncated = false
        while (queue.isNotEmpty()) {
            coroutineContext.ensureActive()
            if (folders >= limits.maxFolders || items.size >= limits.maxItems) {
                truncated = true
                break
            }
            val (folder, depth) = queue.removeFirst()
            folders++
            for (entry in listOrSkip(folder)) {
                if (entry.isFolder) {
                    if (depth < limits.maxDepth) queue.add(entry.path to depth + 1) else truncated = true
                } else if (entry.kind.isMedia) {
                    if (items.size < limits.maxItems) items.add(entry) else truncated = true
                }
            }
            onProgress(ScanProgress(folders, items.size, folder.name))
        }
        return MediaIndex(items, clock(), truncated)
    }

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
