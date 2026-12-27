package nl.nasi.app.data.nas

import kotlinx.serialization.Serializable

/** Eén bestand of map. [modified] is in milliseconden sinds 1970. */
@Serializable
data class NasEntry(val path: NasPath, val isFolder: Boolean, val size: Long, val modified: Long) {
    val name: String get() = path.name
    val kind: FileKind get() = if (isFolder) FileKind.FOLDER else FileKind.fromName(path.name)
}
