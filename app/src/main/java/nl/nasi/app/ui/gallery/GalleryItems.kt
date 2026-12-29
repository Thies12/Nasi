package nl.nasi.app.ui.gallery

import nl.nasi.app.data.backup.backupRoot
import nl.nasi.app.data.library.Photo
import nl.nasi.app.data.nas.FileKind
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.browse.Section
import nl.nasi.app.ui.browse.Target
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.folderItem
import nl.nasi.app.ui.common.monthLabel
import nl.nasi.app.ui.shell.Routes

/** "Maart 2024" voor een maandmap van de fotoback-up (JJJJ/MM); anders null. */
internal fun backupMonth(folder: NasPath): String? {
    val year = folder.parent ?: return null
    if (year.parent != backupRoot(folder.share)) return null
    val month = folder.name.toIntOrNull()?.takeIf { it in 1..12 } ?: return null
    return monthLabel(year.name.toIntOrNull() ?: return null, month)
}

/** Een tegel per map met foto's; de map met de nieuwste foto eerst. [photos] staat al nieuwste eerst. */
internal fun photoAlbums(photos: List<Photo>, account: NasAccount?): List<UiItem> =
    // groupBy houdt de volgorde van het eerste voorkomen.
    photos.groupBy { it.entry.path.parent!! }.map { (folder, inside) ->
        val count = inside.size
        val videos = inside.count { it.entry.kind == FileKind.VIDEO }
        val what = when {
            videos == count -> if (count == 1) "video" else "video's"
            videos > 0 -> "foto's en video's"
            count == 1 -> "foto"
            else -> "foto's"
        }
        val item = folderItem(NasEntry(folder, true, 0, inside[0].taken), account, "$count $what")
        item.copy(
            title = backupMonth(folder) ?: item.title,
            cover = inside[0].entry,
            target = Target.Page(Routes.photoFolder(folder)),
        )
    }

/** De albums als één groep zonder kopje. */
internal fun albumSections(photos: List<Photo>, account: NasAccount?): List<Section> =
    listOf(Section(null, photoAlbums(photos, account)))
