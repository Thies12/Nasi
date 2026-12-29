package nl.nasi.app.ui.home

import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath

/** De hoofdschermen. */
enum class HomeKind(val label: String) { MUSIC("Muziek"), FILM("Film"), PHOTOS("Foto's"), FILES("Bestanden") }

/** Een map met wat er direct in zit; preview is hooguit 3 bestanden. files staat al op volgorde. */
data class FolderItem(
    val path: NasPath,
    val title: String,
    val files: List<NasEntry>,
    val preview: List<NasEntry>,
    val count: Int,
)

/** Rij op een hoofdscherm. folder is de bovenliggende map; [home] is waar bij een rij met thuisvideo's. */
data class FolderShelf(
    val key: String,
    val title: String,
    val folder: NasPath,
    val items: List<FolderItem>,
    val home: Boolean = false,
)
