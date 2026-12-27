package nl.nasi.app.data.index

import kotlinx.serialization.Serializable
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry

/** Alle foto's, video's en muziek die bij de laatste scan gevonden zijn. */
@Serializable
data class MediaIndex(
    val items: List<NasEntry> = emptyList(),
    val scannedAt: Long = 0,
    /** Waar als een limiet bereikt is en niet alles erin staat. */
    val truncated: Boolean = false,
) {
    fun ofKind(kind: FileKind): List<NasEntry> = items.filter { it.kind == kind }
}

data class ScanProgress(val folders: Int, val items: Int, val current: String)

data class ScanLimits(val maxDepth: Int = 10, val maxItems: Int = 20_000, val maxFolders: Int = 3_000)
