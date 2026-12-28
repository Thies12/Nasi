package nl.nasi.app.data.nas

import java.io.InputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Op slot weigert de app al vóór er iets naar de NAS gaat: dit adres bestaat niet. */
class NasReadOnlyTest {
    private val folder = NasPath("map")
    private val client = NasClient(
        NasAccount(host = "192.0.2.1", user = "test", password = "test", personalShare = "map", sharedShare = ""),
        readOnly = true,
    )
    private val untouchable = object : InputStream() {
        override fun read(): Int = error("Er mag niets gelezen worden")
    }

    @Test
    fun `een testversie is op elk adres behalve de test-NAS op slot`() {
        fun locked(host: String, port: Int) = NasAccount(host, port, "test", "test").isReadOnly()
        assertFalse(locked("10.0.2.2", 1445))
        assertTrue(locked("10.0.2.2", 445))
        assertTrue(locked("10.0.2.3", 1445))
        assertTrue(locked("192.168.1.20", 445))
        assertTrue(locked("127.0.0.1", 1445))
        assertTrue(locked("nas.local", 1445))
    }

    @Test
    fun `op slot kan er niets op de NAS gezet worden`() {
        val refused = "Deze testversie kan alleen kijken."
        val file = NasPath("map", "a.txt")
        assertEquals(refused, assertThrows(NasException::class.java) { client.createFolders(folder.child("x")) }.message)
        assertEquals(refused, assertThrows(NasException::class.java) { client.moveFile(file, file, 1) }.message)
        assertEquals(refused, assertThrows(NasException::class.java) { client.deleteTrashed(file, 1) }.message)
        assertFalse(client.canWrite(folder))
        assertEquals(refused, assertThrows(NasException::class.java) { client.createFolder(folder, "nieuw") }.message)
        assertEquals(refused, assertThrows(NasException::class.java) { client.upload(folder, "a.txt", untouchable, 1) }.message)
    }
}
