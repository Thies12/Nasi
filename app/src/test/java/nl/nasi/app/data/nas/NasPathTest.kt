package nl.nasi.app.data.nas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class NasPathTest {
    private val root = NasPath("personal_folder")

    @Test fun namesAndParents() {
        val file = root.child("Foto's").child("Zee.JPG")
        assertEquals("Foto's/Zee.JPG", file.path)
        assertEquals("Zee.JPG", file.name)
        assertEquals("jpg", file.extension)
        assertEquals(root.child("Foto's"), file.parent)
        assertEquals(root, file.parent?.parent)
        assertNull(root.parent)
        assertEquals("personal_folder", root.name)
    }

    @Test fun rejectsIllegalNames() {
        for (name in listOf("", " ", ".", "..", "a/b", "a\\b", "a:b", "a*", "a?", "a\"", "<a", "a|", "a\u0001")) {
            assertThrows(name, IllegalArgumentException::class.java) { root.child(name) }
        }
    }

    @Test fun safeNameReplacesIllegalCharacters() {
        assertEquals("a_b_c.txt", NasPath.safeName("a/b:c.txt"))
        assertEquals("bestand", NasPath.safeName(".."))
    }

    @Test fun uriRoundTrip() {
        val path = root.child("Café & reizen").child("100% #1 (é).txt")
        val uri = path.toUriString()
        assertEquals("nasi://personal_folder/Caf%C3%A9%20%26%20reizen/100%25%20%231%20%28%C3%A9%29.txt", uri)
        assertEquals(path, NasPath.parse(uri))
        assertEquals(root, NasPath.parse(root.toUriString()))
    }

    @Test fun parseRejectsOtherAndEscapingUris() {
        assertThrows(IllegalArgumentException::class.java) { NasPath.parse("file:///etc") }
        assertThrows(IllegalArgumentException::class.java) { NasPath.parse("nasi://share/a/%2E%2E/b") }
        assertThrows(IllegalArgumentException::class.java) { NasPath.parse("nasi://share/a%2Fb") }
    }
}
