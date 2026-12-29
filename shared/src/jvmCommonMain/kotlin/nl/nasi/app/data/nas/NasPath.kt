package nl.nasi.app.data.nas

import kotlinx.serialization.Serializable

/** Een plek op de NAS. [path] gebruikt "/" zonder streep vooraan; "" is de hoofdmap van de share. */
@Serializable
data class NasPath(val share: String, val path: String = "") {
    val isRoot: Boolean get() = path.isEmpty()
    val name: String get() = if (isRoot) share else path.substringAfterLast('/')
    val parent: NasPath? get() = if (isRoot) null else NasPath(share, path.substringBeforeLast('/', ""))
    val extension: String get() = if (isRoot) "" else name.substringAfterLast('.', "").lowercase()

    fun child(name: String): NasPath {
        require(isValidName(name)) { "Deze naam kan niet: $name" }
        return NasPath(share, if (isRoot) name else "$path/$name")
    }

    /** Vaste tekstvorm: nasi://share/gecodeerd/pad */
    fun toUriString(): String {
        val parts = if (isRoot) listOf(share) else listOf(share) + path.split('/')
        return PREFIX + parts.joinToString("/") { PercentCoding.encode(it) }
    }

    companion object {
        const val SCHEME = "nasi"
        private const val PREFIX = "$SCHEME://"
        private const val FORBIDDEN = "\\/:*?\"<>|"

        fun isValidName(name: String): Boolean =
            name.isNotBlank() && name != "." && name != ".." && name.none { it in FORBIDDEN || it < ' ' }

        /** Maakt van een willekeurige bestandsnaam een naam die op de NAS kan. */
        fun safeName(raw: String): String {
            val cleaned = raw.map { if (it in FORBIDDEN || it < ' ') '_' else it }.joinToString("").trim()
            return if (isValidName(cleaned)) cleaned else "bestand"
        }

        fun parse(uri: String): NasPath {
            require(uri.startsWith(PREFIX)) { "Geen Nasi-adres: $uri" }
            val parts = uri.removePrefix(PREFIX).removeSuffix("/").split('/').map { PercentCoding.decode(it) }
            require(isValidName(parts.first())) { "Geen Nasi-adres: $uri" }
            return parts.drop(1).fold(NasPath(parts.first())) { folder, part -> folder.child(part) }
        }
    }
}
