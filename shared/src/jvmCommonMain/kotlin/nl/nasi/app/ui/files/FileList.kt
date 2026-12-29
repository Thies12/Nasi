package nl.nasi.app.ui.files

import nl.nasi.app.data.library.normalize
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.browse.Section
import nl.nasi.app.ui.browse.Sort
import nl.nasi.app.ui.browse.Target
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.arrange
import nl.nasi.app.ui.common.displayName

/**
 * De lijst van één groep: alleen wat alle woorden van [query] in de naam heeft. De mapnaam staat eronder als
 * niet alles in dezelfde map zit. [opened] zijn adressen van geopende bestanden, de laatste eerst.
 */
fun fileList(
    files: List<NasEntry>,
    query: String,
    sort: Sort,
    opened: List<String>,
    account: NasAccount?,
): List<Section> {
    val words = normalize(query).split(' ').filter { it.isNotEmpty() }
    val found = if (words.isEmpty()) files else files.filter { file ->
        val name = normalize(file.name)
        words.all { it in name }
    }
    val manyFolders = files.mapTo(HashSet()) { it.path.parent }.size > 1
    val items = found.map { file ->
        UiItem(
            key = "file:${file.path.toUriString()}",
            title = file.name,
            subtitle = if (manyFolders) file.path.parent!!.displayName(account) else null,
            cover = file,
            target = Target.File(file),
            added = file.modified,
            folder = file.path.parent,
        )
    }
    return arrange(items, sort, opened)
}
