package nl.nasi.app.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.net.ServerSocket
import kotlin.concurrent.thread

class UpdateTest {
    @get:Rule val folder = TemporaryFolder()

    private fun json(tag: String, extra: String = "", apk: String = "Nasi-1.2.3.apk") = """
        {"tag_name":"$tag","body":"Nieuw: alles","onbekend":1 $extra,"assets":[
          {"name":"$apk","browser_download_url":"https://example.invalid/a.apk","size":10},
          {"name":"$apk.sha256","browser_download_url":"https://example.invalid/a.sha256","size":64}]}
    """

    @Test fun comparesVersions() {
        fun version(text: String) = AppVersion.parse(text)!!
        assertTrue(version("v1.2.10") > version("1.2.9"))
        assertTrue(version("2.0.0") > version("1.99.99"))
        assertTrue(version("1.0.0") < version("1.0.1"))
        assertEquals(version("v1.0.0"), version("1.0.0"))
        for (bad in listOf("", "1.2", "1.2.3-beta", "latest", "1.2.3.4")) assertNull(bad, AppVersion.parse(bad))
    }

    @Test fun parsesAReleaseAndItsAssets() {
        val release = ReleaseParser.parse(json("v1.2.3"))!!
        assertEquals(AppVersion(1, 2, 3), release.version)
        assertEquals("Nieuw: alles", release.notes)
        assertEquals("https://example.invalid/a.apk", release.fileUrl)
        assertEquals("https://example.invalid/a.sha256", release.checksumUrl)
        assertEquals(10L, release.size)
    }

    @Test fun rejectsUnusableReleases() {
        assertNull(ReleaseParser.parse("niet eens json"))
        assertNull(ReleaseParser.parse("""{"message":"API rate limit exceeded"}"""))
        assertNull(ReleaseParser.parse(json("v1.2.3", ""","draft":true""")))
        assertNull(ReleaseParser.parse(json("v1.2.3", ""","prerelease":true""")))
        assertNull(ReleaseParser.parse(json("v1.2.4")))
        assertNull(ReleaseParser.parse(json("v1.2.3", apk = "ander.apk")))
    }

    @Test fun checksumMustMatch() {
        val file = folder.newFile().apply { writeText("abc") }
        val sum = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        assertTrue(Checksum.matches(file, "$sum  Nasi-1.2.3.apk\n"))
        assertTrue(Checksum.matches(file, sum.uppercase()))
        assertFalse(Checksum.matches(file, sum.replace('b', 'c')))
        assertFalse(Checksum.matches(file, ""))
        file.appendText("d")
        assertFalse(Checksum.matches(file, sum))
    }

    /** Een server die één keer antwoordt. */
    private fun serveOnce(status: String, body: String, block: (String) -> Unit): String {
        var request = ""
        ServerSocket(0).use { server ->
            val worker = thread {
                server.accept().use { socket ->
                    val reader = socket.getInputStream().bufferedReader()
                    request = generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.joinToString("\n")
                    val head = "HTTP/1.1 $status\r\nContent-Length: ${body.length}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().write((head + body).toByteArray())
                }
            }
            block("http://127.0.0.1:${server.localPort}")
            worker.join()
        }
        return request
    }

    @Test fun asksForTheLatestReleaseAnonymously() {
        val request = serveOnce("200 OK", "{}") { assertEquals("{}", UpdateClient(it).latestJson()) }
        assertTrue(request.startsWith("GET /releases/latest "))
        assertTrue(request.contains("User-Agent: Nasi\n") || request.endsWith("User-Agent: Nasi"))
        assertFalse(request.contains("Authorization"))
    }

    @Test fun noReleaseYetIsNotAnError() {
        serveOnce("404 Not Found", "") { assertNull(UpdateClient(it).latestJson()) }
        serveOnce("403 Forbidden", "") { url ->
            assertThrows(IOException::class.java) { UpdateClient(url).latestJson() }
        }
    }

    @Test fun refusesPlainHttpWithAnHttpsServer() {
        assertThrows(IOException::class.java) { UpdateClient("https://example.invalid").text("http://example.invalid/x") }
    }
}
