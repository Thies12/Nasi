package nl.nasi.app.data.index

import kotlinx.serialization.Serializable
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

/** Verhoog als de index iets nieuws moet bevatten; een oudere wordt dan opnieuw opgebouwd. */
const val INDEX_VERSION = 2

/** Alle bestanden en mappen die bij de laatste scan gevonden zijn. */
@Serializable
data class MediaIndex(
    val items: List<NasEntry> = emptyList(),
    val scannedAt: Long = 0,
    /** Waar als een limiet bereikt is en niet alles erin staat. */
    val truncated: Boolean = false,
    /** Waar zolang (of als) de eerste scan niet af is. */
    val partial: Boolean = false,
    val folders: List<NasEntry> = emptyList(),
    val version: Int = 1,
) {
    fun ofKind(kind: FileKind): List<NasEntry> = items.filter { it.kind == kind }

    /** Vervangt wat direct in [folder] zit door [entries]; verdwenen mappen gaan met hun inhoud weg. */
    fun withFolder(folder: NasPath, entries: List<NasEntry>): MediaIndex {
        val kept = entries.filter { it.isFolder }.mapTo(HashSet()) { it.path }
        val gone = folders.filter { it.path.parent == folder && it.path !in kept }.map { it.path }
        fun stays(entry: NasEntry): Boolean =
            entry.path.parent != folder && gone.none { lost ->
                entry.path.share == lost.share && (entry.path == lost || entry.path.path.startsWith(lost.path + "/"))
            }
        return copy(
            items = items.filter(::stays) + entries.filter { !it.isFolder },
            folders = folders.filter(::stays) + entries.filter { it.isFolder },
        )
    }
}

/** [listed] is het aantal mappen dat echt van de NAS opgevraagd is. */
data class ScanProgress(val folders: Int, val items: Int, val current: String, val listed: Int = 0)

data class ScanLimits(
    val maxDepth: Int = 10,
    /** Foto's, video's en muziek. */
    val maxItems: Int = 30_000,
    /** Documenten en andere bestanden. */
    val maxOther: Int = 10_000,
    val maxFolders: Int = 5_000,
)
