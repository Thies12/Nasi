package nl.nasi.app.data.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileKindAndSortingTest {
    private fun entry(name: String, folder: Boolean = false) =
        NasEntry(NasPath("s").child(name), folder, 1, 0)

    @Test fun kindsFromNames() {
        assertEquals(FileKind.IMAGE, FileKind.fromName("a.HEIC"))
        assertEquals(FileKind.VIDEO, FileKind.fromName("a.b.mkv"))
        assertEquals(FileKind.AUDIO, FileKind.fromName("a.mp3"))
        assertEquals(FileKind.DOCUMENT, FileKind.fromName("a.pdf"))
        assertEquals(FileKind.OTHER, FileKind.fromName("mp3"))
        assertEquals(FileKind.FOLDER, entry("x.mp3", folder = true).kind)
    }

    @Test fun naturalOrder() {
        val names = listOf("foto 10", "Foto 2", "foto 1", "b", "A", "2", "10", "foto 02b")
        assertEquals(
            listOf("2", "10", "A", "b", "foto 1", "Foto 2", "foto 02b", "foto 10"),
            names.sortedWith(NaturalOrder),
        )
    }

    @Test fun foldersComeFirst() {
        val sorted = listOf(entry("a.txt"), entry("z", true), entry("B", true)).sortedForDisplay()
        assertEquals(listOf("B", "z", "a.txt"), sorted.map { it.name })
    }

    @Test fun hidesSystemFiles() {
        for (name in listOf(".x", "@eaDir", "#recycle", "thumbs.db", "Desktop.ini")) {
            assertTrue(name, HiddenFiles.isHidden(name, 0))
        }
        assertTrue(HiddenFiles.isHidden("a", 0x2))
        assertTrue(HiddenFiles.isHidden("a", 0x4))
        assertFalse(HiddenFiles.isHidden("Schelpen #1.jpg", 0x20))
        assertTrue(HiddenFiles.isHidden("Picasa.ini", 0x20))
        assertFalse(HiddenFiles.isHidden("instellingen.ini", 0x20))
    }

    @Test fun collisionNames() {
        assertEquals("foto.jpg", NameCollision.candidate("foto.jpg", 0))
        assertEquals("foto (1).jpg", NameCollision.candidate("foto.jpg", 1))
        assertEquals("a.tar (2).gz", NameCollision.candidate("a.tar.gz", 2))
        assertEquals("lijst (1)", NameCollision.candidate("lijst", 1))
        assertEquals(".env (1)", NameCollision.candidate(".env", 1))
    }
}
