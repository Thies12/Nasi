package nl.nasi.app.ui.viewer

import nl.nasi.app.data.library.Catalog
import nl.nasi.app.data.library.galleryPhotos
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.common.Origin

/**
 * De foto's waar je vanuit [origin] doorheen bladert, in de volgorde van het raster waar je vandaan komt. Leeg
 * bij een gewone map: die wordt van de NAS gelezen. Video's staan er nooit in.
 */
fun viewerList(catalog: Catalog, origin: Origin, path: NasPath, personal: String?, shared: String?): List<NasEntry> {
    val photos = when (origin) {
        Origin.FOLDER -> return emptyList()
        Origin.PHOTOS_ALL -> galleryPhotos(catalog, null)
        Origin.PHOTOS_PERSONAL -> galleryPhotos(catalog, personal)
        Origin.PHOTOS_SHARED -> galleryPhotos(catalog, shared)
        Origin.PHOTO_FOLDER -> galleryPhotos(catalog, path.share).filter { it.entry.path.parent == path.parent }
    }
    return photos.map { it.entry }
}
