package nl.nasi.app

import nl.nasi.app.data.index.MediaIndex
import nl.nasi.app.data.library.buildCatalog
import nl.nasi.app.data.library.galleryPhotos
import nl.nasi.app.data.library.galleryTimeline
import nl.nasi.app.data.nas.NasEntry
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.ui.browse.photoSections
import nl.nasi.app.ui.common.Origin
import nl.nasi.app.ui.viewer.viewerList
import org.junit.Assert.assertEquals
import org.junit.Test

class GalleryTest {
    private fun file(path: String, modified: Long = 1, share: String = "eigen") =
        NasEntry(path.split('/').fold(NasPath(share)) { folder, part -> folder.child(part) }, false, 1, modified)

    private val items = listOf(
        file("Vakantie/IMG_20240301_080000.jpg"),
        file("Vakantie/front-deur.jpg", 500),
        file("Vakantie/VID_20240302_080000.mp4"),
        file("Foto's/Telefoon/2024/03/IMG_20240310_120000.jpg"),
        file("Foto's/Telefoon/2024/03/VID_20240305_120000.mp4"),
        file("Foto's/Telefoon/2024/04/VID_20240401_120000.mp4"),
        file("Foto's/Telefoon/2024/02/IMG_20240201_120000.jpg"),
        file("Muziek/Album/01.mp3"),
        file("Muziek/Album/scan.jpg"),
        file("Los/cover.jpg"),
        file("Los/AlbumArtSmall.jpg"),
        file("Los/Iets-poster.jpg"),
        file("IMG_20250101_090000.jpg", share = "samen"),
        file("Foto's/Telefoon/2025/01/VID_20250102_090000.mp4", share = "samen"),
    )
    private val catalog = buildCatalog(MediaIndex(items), emptyMap())

    private fun names(entries: List<NasEntry>) = entries.map { it.path.name }

    @Test fun oneStrayAudioFileDoesNotHideAPhotoFolder() {
        val mixed = buildCatalog(
            MediaIndex(listOf(file("Reis/memo.m4a"), file("Reis/a.jpg"), file("Reis/b.jpg"), file("Reis/cover.jpg"))),
            emptyMap(),
        )
        assertEquals(listOf("a.jpg", "b.jpg"), names(galleryPhotos(mixed, "eigen").map { it.entry }).sorted())
    }

    @Test fun coverNamesAreHiddenOnlyBesideMusicOrVideo() {
        val items = listOf("Album/01.mp3", "Album/02.mp3", "Album/cover.jpg", "Album/scan.jpg", "Clips/clip.mp4",
            "Clips/back.jpg", "Clips/x-poster.jpg", "Reis/front.jpg", "Reis/back.jpg").map { file(it) }
        val photos = galleryPhotos(buildCatalog(MediaIndex(items), emptyMap()), "eigen")
        assertEquals(listOf("back.jpg", "front.jpg"), names(photos.map { it.entry }).sorted())
    }

    @Test fun coversPostersAndImagesBesideMusicAreNotPhotos() {
        // Los staan hoesnamen zonder muziek of video ernaast; dat zijn gewone foto's.
        assertEquals(
            listOf(
                "IMG_20240310_120000.jpg",
                "IMG_20240301_080000.jpg",
                "IMG_20240201_120000.jpg",
                "front-deur.jpg",
                "cover.jpg",
                "AlbumArtSmall.jpg",
                "Iets-poster.jpg",
            ),
            names(galleryPhotos(catalog, "eigen").map { it.entry }),
        )
    }

    @Test fun allOwnVideosStandAtTheirDateInTheTimelineOfTheirShare() {
        assertEquals(
            listOf(
                "VID_20240401_120000.mp4",
                "IMG_20240310_120000.jpg",
                "VID_20240305_120000.mp4",
                "VID_20240302_080000.mp4",
                "IMG_20240301_080000.jpg",
                "IMG_20240201_120000.jpg",
                "front-deur.jpg",
                "cover.jpg",
                "AlbumArtSmall.jpg",
                "Iets-poster.jpg",
            ),
            names(galleryTimeline(catalog, "eigen").map { it.entry }),
        )
        assertEquals(
            listOf("VID_20250102_090000.mp4", "IMG_20250101_090000.jpg"),
            names(galleryTimeline(catalog, "samen").map { it.entry }),
        )
    }

    @Test fun theViewerHasThePhotosOfTheTimelineInTheSameOrder() {
        val shown = photoSections(galleryTimeline(catalog, "eigen"), Origin.PHOTOS_PERSONAL)
            .flatMap { section -> section.items.map { it.cover!! } }
        val opened = file("Vakantie/IMG_20240301_080000.jpg").path
        val viewer = viewerList(catalog, Origin.PHOTOS_PERSONAL, opened, "eigen", "samen")
        assertEquals(shown.filterNot { it.name.endsWith(".mp4") }, viewer)
        // Video's staan ertussen in de tijdlijn; in het bladeren tellen die niet mee.
        assertEquals(1, viewer.indexOfFirst { it.path == opened })
    }

    @Test fun anAlbumViewerStaysInItsFolder() {
        val opened = file("Foto's/Telefoon/2024/03/IMG_20240310_120000.jpg").path
        val viewer = viewerList(catalog, Origin.PHOTO_FOLDER, opened, "eigen", "samen")
        assertEquals(listOf("IMG_20240310_120000.jpg"), names(viewer))
    }
}
