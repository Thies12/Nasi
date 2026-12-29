package nl.nasi.desktop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SafeFilesTest {
    @Test
    fun programsAndScriptsAreNeverOpened() {
        val never = "exe bat cmd ps1 msi js vbs lnk scr hta com jar reg url html svg docm xlsm dll zip"
        never.split(' ').forEach { assertFalse(it, mayOpen("x.$it")) }
        assertFalse(mayOpen("zonder extensie"))
        // Windows gooit punten en spaties achteraan weg; daarachter mag zich niets verstoppen.
        assertFalse(mayOpen("foto.jpg.exe"))
        assertFalse(mayOpen("start.exe. "))
        assertFalse(mayOpen("lijst.txt:kwaad.exe"))
    }

    @Test
    fun ordinaryFilesAreOpened() {
        listOf("brief.PDF", "lied.mp3", "film.mkv", "foto.HEIC", "cijfers.xlsx").forEach { assertTrue(it, mayOpen(it)) }
    }

    @Test
    fun namesStayInsideTheFolder() {
        assertFalse(safeName("..\\..\\evil.pdf").contains('\\'))
        assertEquals("_CON.txt", safeName("CON.txt"))
        assertEquals("bestand", safeName(".."))
    }

    @Test
    fun existingFilesAreNeverReplaced() {
        val folder = Files.createTempDirectory("nasi").toFile()
        try {
            File(folder, "a.pdf").writeText("x")
            assertEquals("a (1).pdf", freePlace(folder, "a.pdf").name)
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun passwordIsNotStoredAsText() {
        val box = WindowsPasswordBox()
        val hidden = box.encrypt("geheim-woord")
        assertNotEquals("geheim-woord", hidden)
        assertEquals("geheim-woord", box.decrypt(hidden))
    }

    @Test
    fun settingsSurviveARestart() {
        val folder = Files.createTempDirectory("nasi").toFile()
        try {
            val file = File(folder, "ui.json")
            FilePrefs(file).edit {
                putString("s", "tekst")
                putBoolean("b", true)
                putInt("i", -5)
            }
            val again = FilePrefs(file)
            assertEquals("tekst", again.getString("s", null))
            assertTrue(again.getBoolean("b", false))
            assertEquals(-5, again.getInt("i", 0))
        } finally {
            folder.deleteRecursively()
        }
    }
}
