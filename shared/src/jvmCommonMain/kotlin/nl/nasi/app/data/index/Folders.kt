package nl.nasi.app.data.index

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

/** Hetzelfde als `parent == folder`, maar zonder voor elk bestand een nieuw pad te maken. */
internal fun NasPath.isDirectlyIn(folder: NasPath): Boolean {
    if (isRoot || share != folder.share) return false
    val slash = path.lastIndexOf('/')
    return if (folder.isRoot) slash < 0 else slash == folder.path.length && path.startsWith(folder.path)
}

/** Per map wat er direct in zit. */
internal fun byParent(entries: List<NasEntry>): Map<NasPath, List<NasEntry>> {
    val result = HashMap<NasPath, ArrayList<NasEntry>>()
    var folder: NasPath? = null
    var list = ArrayList<NasEntry>()
    for (entry in entries) {
        // Bestanden uit dezelfde map staan bij elkaar.
        if (folder == null || !entry.path.isDirectlyIn(folder)) {
            val parent = entry.path.parent ?: continue
            folder = parent
            list = result.getOrPut(parent) { ArrayList() }
        }
        list.add(entry)
    }
    return result
}
