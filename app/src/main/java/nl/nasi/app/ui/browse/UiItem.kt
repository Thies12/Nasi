package nl.nasi.app.ui.browse

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.Origin

/** Wat er gebeurt als je op een tegel of regel tikt. */
sealed interface Target {
    data class File(val entry: NasEntry, val siblings: List<NasEntry> = listOf(entry), val origin: Origin = Origin.FOLDER) : Target
    data class Page(val route: String) : Target
    data class Folder(val path: NasPath) : Target
}

/** Eén tegel of regel, waar hij ook staat. */
data class UiItem(
    val key: String,
    val title: String,
    val subtitle: String?,
    val cover: NasEntry?,
    val target: Target,
    /** Waarop A-Z sorteert; blijft gelijk als er later betere titels komen. */
    val sortTitle: String = title,
    val added: Long = 0,
    val round: Boolean = false,
    val progress: Float? = null,
    /** Waar het staat, voor "Open map" en het filter Mijn map / Gezamenlijk. */
    val folder: NasPath? = null,
    /** Poster om te tonen in plaats van [cover]; openen en sorteren blijven op [cover] gaan. */
    val picture: NasEntry? = null,
)

/** Een groep met een kopje dat blijft staan; [label] komt in de ballon van de schuifbalk. */
data class Section(val header: String?, val items: List<UiItem>, val label: String = header.orEmpty())
