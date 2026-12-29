package nl.nasi.app.data.nas

import kotlinx.coroutines.runBlocking
import nl.nasi.app.data.index.MediaScanner
import nl.nasi.app.data.nas.NasException.Reason
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.CancellationException
import kotlin.random.Random

/** Draait tegen de testserver; wordt overgeslagen als die er niet is. */
class NasClientIntegrationTest {
    private val workName = "zz-test-" + UUID.randomUUID().toString().take(8)
    private val clients = mutableListOf<NasClient>()
    private var running = false

    private fun client(user: String = "persoon1") = NasClient(TestNas.account(user)).also { clients += it }

    @Before fun setUp() {
        TestNas.assumeRunning()
        running = true
    }

    @After fun tearDown() {
        clients.forEach { it.close() }
        if (running) TestNas.shell("rm -rf /data/persoon*/zz-test-* /data/testshare/zz-test-*")
    }

    private fun NasClient.workFolder(): NasPath = createFolder(account.personalRoot, workName)

    private fun NasClient.put(folder: NasPath, name: String, data: ByteArray): NasPath =
        upload(folder, name, ByteArrayInputStream(data), data.size.toLong())

    private fun NasClient.get(path: NasPath): ByteArray =
        ByteArrayOutputStream().also { download(path, it) }.toByteArray()

    private fun sha256(data: ByteArray) = MessageDigest.getInstance("SHA-256").digest(data)

    private fun assertReason(reason: Reason, block: () -> Unit) {
        assertEquals(reason, assertThrows(NasException::class.java) { block() }.reason)
    }

    private fun hiddenFiles(folder: String) = TestNas.shell("find '$folder' -name '.nasi-*'").trim()

    @Test fun readsOnlyTheStartOfAFile() {
        val client = client()
        val folder = client.workFolder()
        val data = Random(7).nextBytes(300_000)
        val big = client.put(folder, "groot.bin", data)
        val small = client.put(folder, "klein.bin", data.copyOf(10))
        assertArrayEquals(data.copyOf(128 * 1024), client.readStart(big, 128 * 1024))
        assertArrayEquals(data.copyOf(10), client.readStart(small, 128 * 1024))
    }

    @Test fun rightAndWrongLogin() {
        client().testLogin()
        assertReason(Reason.WRONG_LOGIN) { NasClient(TestNas.account(password = "fout")).use { it.testLogin() } }
        assertReason(Reason.WRONG_LOGIN) { NasClient(TestNas.account("onbekend")).use { it.testLogin() } }
    }

    @Test fun unreachableServer() {
        val refused = TestNas.account().copy(port = 1)
        assertReason(Reason.UNREACHABLE) { NasClient(refused).use { it.testLogin() } }
        val silent = TestNas.account().copy(host = "10.255.255.1")
        val start = System.currentTimeMillis()
        assertReason(Reason.UNREACHABLE) { NasClient(silent).use { it.testLogin() } }
        assertTrue(System.currentTimeMillis() - start < 15_000)
        val unknown = TestNas.account().copy(host = "bestaat-niet.invalid")
        assertReason(Reason.UNREACHABLE) { NasClient(unknown).use { it.list(NasPath("personal_folder")) } }
    }

    @Test fun closedClientDoesNotReconnect() {
        val nas = client()
        nas.testLogin()
        nas.close()
        assertReason(Reason.OTHER) { nas.list(nas.account.personalRoot) }
    }

    @Test fun bothSharesAndMissingShare() {
        val nas = client()
        nas.checkShare("personal_folder")
        nas.checkShare(TestNas.SHARED)
        assertReason(Reason.SHARE_MISSING) { nas.checkShare("bestaatniet") }
        val names = nas.list(nas.account.personalRoot).map { it.name }
        assertTrue(names.containsAll(listOf("Documenten", "Foto's", "Muziek", "Video's", "geheim-persoon1.txt")))
        assertTrue(nas.list(nas.account.sharedRoot!!).any { it.name == "Albums" })
        assertTrue(nas.stat(nas.account.personalRoot).isFolder)
    }

    @Test fun findsTheShares() {
        val shares = client().listShares()
        assertNotNull(shares)
        assertEquals(listOf("personal_folder", TestNas.SHARED), shares!!.map { it.name })
        assertTrue(shares.all { it.accessible })
        assertEquals(listOf(true, true), client("persoon2").listShares()!!.map { it.accessible })
    }

    @Test fun manyFilesSortNaturally() {
        val nas = client()
        val photos = nas.list(NasPath("personal_folder", "Foto's/Veel foto's"))
        assertEquals((1..200).map { "foto $it.jpg" }, photos.map { it.name })
        assertTrue(photos.all { it.size > 0 && it.modified > 0 && it.kind == FileKind.IMAGE })
    }

    @Test fun otherUserCannotSeeOrWrite() {
        val other = client("persoon2")
        val own = other.list(other.account.personalRoot).map { it.name }
        assertFalse("geheim-persoon1.txt" in own)
        assertReason(Reason.NOT_FOUND) { other.stat(NasPath("personal_folder", "geheim-persoon1.txt")) }

        val shared = other.account.sharedRoot!!
        assertTrue(other.list(shared).isNotEmpty())
        assertFalse(other.canWrite(shared))
        assertFalse(other.canWrite(shared.child("Films")))
        assertReason(Reason.NO_ACCESS) { other.put(shared, "mag-niet.txt", byteArrayOf(1)) }
        assertReason(Reason.NO_ACCESS) { other.createFolder(shared, workName) }
        assertEquals("", hiddenFiles("/data/testshare"))
        assertFalse(other.list(shared).any { it.name == "mag-niet.txt" })
        assertTrue(other.canWrite(other.account.personalRoot))
    }

    @Test fun adminMayWriteShared() {
        val admin = client()
        val shared = admin.account.sharedRoot!!
        assertTrue(admin.canWrite(shared))
        val folder = admin.createFolder(shared, workName)
        val file = admin.put(folder, "van-admin.txt", "hallo".toByteArray())
        assertArrayEquals("hallo".toByteArray(), client("persoon2").get(file))
    }

    @Test fun canWriteChangesNothing() {
        val nas = client()
        val folder = nas.workFolder()
        assertTrue(nas.canWrite(folder))
        assertTrue(nas.list(folder).isEmpty())
        assertReason(Reason.NOT_FOUND) { nas.canWrite(folder.child("weg")) }
    }

    @Test fun uploadDownloadRoundTrip() {
        val nas = client()
        val folder = nas.workFolder()
        val data = Random(1).nextBytes(5 * 1024 * 1024 + 123)
        val progress = mutableListOf<Long>()
        val file = nas.upload(folder, "groot.bin", ByteArrayInputStream(data), data.size.toLong(), { progress += it })
        assertEquals(data.size.toLong(), progress.last())
        assertEquals(data.size.toLong(), nas.stat(file).size)
        assertArrayEquals(sha256(data), sha256(nas.get(file)))
        assertEquals("", hiddenFiles("/data/persoon1/$workName"))
    }

    @Test fun emptyFileAndUnknownSize() {
        val nas = client()
        val folder = nas.workFolder()
        val empty = nas.upload(folder, "leeg.txt", ByteArrayInputStream(ByteArray(0)), null)
        assertEquals(0L, nas.stat(empty).size)
        assertEquals(0, nas.get(empty).size)
    }

    @Test fun neverOverwrites() {
        val nas = client()
        val folder = nas.workFolder()
        val names = listOf("eerste", "tweede", "derde").map { nas.put(folder, "foto.jpg", it.toByteArray()).name }
        assertEquals(listOf("foto.jpg", "foto (1).jpg", "foto (2).jpg"), names)
        assertEquals("eerste", String(nas.get(folder.child("foto.jpg"))))
        // Ook een map met dezelfde naam, of andere hoofdletters, telt als bezet.
        nas.createFolder(folder, "map")
        assertEquals("map (1)", nas.put(folder, "map", byteArrayOf(1)).name)
        assertEquals("FOTO (3).JPG", nas.put(folder, "FOTO.JPG", byteArrayOf(1)).name)
        assertReason(Reason.OTHER) { nas.createFolder(folder, "map") }
    }

    @Test fun cancelledUploadLeavesNothing() {
        val nas = client()
        val folder = nas.workFolder()
        val data = ByteArray(4 * 1024 * 1024)
        var written = 0L
        assertThrows(CancellationException::class.java) {
            nas.upload(folder, "half.bin", ByteArrayInputStream(data), data.size.toLong(), { written = it }, { written > 0 })
        }
        assertEquals("", TestNas.shell("ls -A '/data/persoon1/$workName'").trim())
    }

    @Test fun brokenSourceLeavesNothing() {
        val nas = client()
        val folder = nas.workFolder()
        val broken = object : InputStream() {
            override fun read(): Int = throw java.io.IOException("kapot")
        }
        assertReason(Reason.OTHER) { nas.upload(folder, "stuk.bin", broken, null) }
        assertReason(Reason.OTHER) { nas.upload(folder, "kort.bin", ByteArrayInputStream(ByteArray(10)), 20) }
        assertEquals("", TestNas.shell("ls -A '/data/persoon1/$workName'").trim())
    }

    @Test fun randomAccessReads() {
        val nas = client()
        val data = Random(2).nextBytes(3 * 1024 * 1024)
        val path = nas.put(nas.workFolder(), "toegang.bin", data)
        nas.openRead(path).use { file ->
            assertEquals(data.size.toLong(), file.size)
            for (position in listOf(2_000_000, 0, data.size - 100, 1234)) {
                val buffer = ByteArray(100)
                assertEquals(100, file.read(position.toLong(), buffer, 0, 100))
                assertArrayEquals(data.copyOfRange(position, position + 100), buffer)
            }
            val buffer = ByteArray(100)
            assertEquals(10, file.read(data.size - 10L, buffer, 0, 100))
            assertEquals(-1, file.read(data.size.toLong(), buffer, 0, 100))
            val reader = BlockReader(file)
            assertEquals(50, reader.read(600_000, buffer, 25, 50))
            assertArrayEquals(data.copyOfRange(600_000, 600_050), buffer.copyOfRange(25, 75))
        }
        assertReason(Reason.NOT_FOUND) { nas.openRead(path.parent!!.child("weg.bin")) }
    }

    @Test fun specialCharacters() {
        val nas = client()
        val folder = nas.createFolder(nas.workFolder(), "Café & #1 100% (é)")
        val file = nas.put(folder, "Ünïcode %20 #2 – 日本.txt", "tekst".toByteArray())
        assertEquals(listOf(file.name), nas.list(folder).map { it.name })
        assertEquals(5L, nas.stat(NasPath.parse(file.toUriString())).size)
        assertEquals("tekst", String(nas.get(file)))
        assertNotNull(nas.list(NasPath("personal_folder", "Foto's/Zomer 2026/Strand")).find { it.name == "100% zon.jpg" })
    }

    @Test fun scansTheSeededMedia() = runBlocking {
        val nas = client()
        val index = MediaScanner(nas::list).scan(listOf(nas.account.personalRoot, nas.account.sharedRoot!!))
        assertTrue(index.ofKind(FileKind.IMAGE).size >= 208)
        assertTrue(index.ofKind(FileKind.VIDEO).size >= 4)
        assertTrue(index.ofKind(FileKind.AUDIO).size >= 5)
    }

    @Test fun recoversAfterServerRestart() {
        val nas = client()
        val data = Random(3).nextBytes(2 * 1024 * 1024)
        val path = nas.put(nas.workFolder(), "blijft.bin", data)
        val before = nas.list(nas.account.personalRoot).map { it.name }
        nas.openRead(path).use { file ->
            val buffer = ByteArray(100)
            file.read(0, buffer, 0, 100)
            TestNas.restart()
            assertEquals(before, nas.list(nas.account.personalRoot).map { it.name })
            assertEquals(100, file.read(1_000_000, buffer, 0, 100))
            assertArrayEquals(data.copyOfRange(1_000_000, 1_000_100), buffer)
            TestNas.restart()
            assertEquals(100, file.read(500_000, buffer, 0, 100))
        }
    }

    @Test fun uploadIsNotReplayedAfterRestart() {
        val nas = client()
        val folder = nas.workFolder()
        val data = ByteArray(3 * 1024 * 1024)
        var restarted = false
        val restartHalfway = { _: Long ->
            if (!restarted) TestNas.restart()
            restarted = true
        }
        assertReason(Reason.INTERRUPTED) {
            nas.upload(folder, "onderbroken.bin", ByteArrayInputStream(data), data.size.toLong(), restartHalfway)
        }
        assertEquals("", TestNas.shell("ls -A '/data/persoon1/$workName'").trim())
    }
}
