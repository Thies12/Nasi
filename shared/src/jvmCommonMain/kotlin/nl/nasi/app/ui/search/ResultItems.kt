package nl.nasi.app.ui.search

import nl.nasi.app.data.library.Album
import nl.nasi.app.data.library.Artist
import nl.nasi.app.data.library.ResultType
import nl.nasi.app.data.library.SearchDoc
import nl.nasi.app.data.library.Series
import nl.nasi.app.data.library.Track
import nl.nasi.app.data.library.Video
import nl.nasi.app.data.library.parseEpisode
import nl.nasi.app.data.library.timeline
import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.ui.browse.UiItem
import nl.nasi.app.ui.browse.albumItem
import nl.nasi.app.ui.browse.artistItem
import nl.nasi.app.ui.browse.documentItem
import nl.nasi.app.ui.browse.folderItem
import nl.nasi.app.ui.browse.location
import nl.nasi.app.ui.browse.photoItem
import nl.nasi.app.ui.browse.seriesItem
import nl.nasi.app.ui.browse.songItem
import nl.nasi.app.ui.browse.videoItem

private val KIND_NAMES = mapOf(
    ResultType.ARTIST to "Artiest",
    ResultType.ALBUM to "Album",
    ResultType.SONG to "Nummer",
    ResultType.SERIES to "Serie",
    ResultType.VIDEO to "Film",
    ResultType.HOME_VIDEO to "Eigen video",
    ResultType.PHOTO to "Foto",
    ResultType.FOLDER to "Map",
    ResultType.DOCUMENT to "Bestand",
)

/** Een zoekresultaat met altijd de plek erbij. */
fun resultItem(doc: SearchDoc, account: NasAccount?): UiItem {
    val item = when (val ref = doc.ref) {
        is Artist -> artistItem(ref)
        is Album -> albumItem(ref)
        is Track -> songItem(ref, listOf(ref.entry))
        is Series -> seriesItem(ref)
        is Video -> videoItem(ref)
        is NasEntry -> when (doc.type) {
            ResultType.PHOTO -> photoItem(timeline(listOf(ref)).single())
            ResultType.FOLDER -> folderItem(ref, account)
            else -> documentItem(ref)
        }
        else -> error("Onbekend zoekresultaat")
    }
    val episode = doc.type == ResultType.VIDEO && item.cover?.let { parseEpisode(it.path) } != null
    val kind = if (episode) "Aflevering" else KIND_NAMES.getValue(doc.type)
    return item.copy(title = doc.title.takeIf { doc.type == ResultType.VIDEO } ?: item.title,
        subtitle = "$kind · ${location(doc.folder, account)}")
}
