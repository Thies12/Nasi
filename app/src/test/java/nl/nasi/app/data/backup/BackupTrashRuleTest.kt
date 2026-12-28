package nl.nasi.app.data.backup

import nl.nasi.app.data.nas.NasAccount
import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasException
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.NasTrash
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Buiten de prullenbak weigert de app al vóór er verbinding is: dit adres bestaat niet. */
class BackupTrashRuleTest {
    private val client = NasClient(
        NasAccount(host = "192.0.2.1", user = "test", password = "test", personalShare = "map"),
        readOnly = false,
    )

    @Test
    fun `verwijderen kan niet buiten de prullenbak`() {
        val outside = listOf(
            NasPath("map", "Foto's/Telefoon/2024/03/a.jpg"),
            NasPath("map", "Foto's/Telefoon/.nasi-prullenbak"),
            NasPath("map", "Foto's/Telefoon/.nasi-prullenbak-oud/a.jpg"),
            NasPath("map", "Foto's/Telefoon/.nasi-prullenbak/../2024/a.jpg"),
            NasPath("map", "Foto's\\.nasi-prullenbak\\a.jpg"),
            NasPath("map"),
        )
        for (path in outside) {
            val error = assertThrows(NasException::class.java) { client.deleteTrashed(path, 1) }
            assertEquals(path.path, "Alleen uit de prullenbak kan iets verwijderd worden.", error.message)
        }
    }

    @Test
    fun `de plek in de prullenbak telt als prullenbak`() {
        val original = backupRoot("map").child("2024").child("03").child("a.jpg")
        assertFalse(NasTrash.contains(original))
        assertTrue(NasTrash.contains(trashPlace(original)))
        assertEquals("Foto's/Telefoon/.nasi-prullenbak/2024/03/a.jpg", trashPlace(original).path)
    }
}
