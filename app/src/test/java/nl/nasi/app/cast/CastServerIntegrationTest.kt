package nl.nasi.app.cast

import nl.nasi.app.data.nas.NasClient
import nl.nasi.app.data.nas.NasPath
import nl.nasi.app.data.nas.TestNas
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Haalt een testvideo van de test-NAS op via de castserver. */
class CastServerIntegrationTest {
    @Before fun server() = TestNas.assumeRunning()

    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun fetch(url: String, range: String? = null): ByteArray {
        val connection = URI(url).toURL().openConnection() as HttpURLConnection
        range?.let { connection.setRequestProperty("Range", it) }
        assertEquals(if (range == null) 200 else 206, connection.responseCode)
        return connection.inputStream.use { it.readBytes() }
    }

    @Test fun videoArrivesUnchanged() {
        NasClient(TestNas.account()).use { client ->
            CastServer(InetAddress.getByName("127.0.0.1"), 8).use { server ->
                val account = client.account
                val video = NasPath(account.personalShare, "Video's/Vakantiefilm.mp4")
                val direct = ByteArrayOutputStream().also { client.download(video, it) }.toByteArray()
                val url = server.add(NasContent(client, video, "video/mp4"))

                assertEquals(sha(direct), sha(fetch(url)))

                val parts = ByteArrayOutputStream()
                val step = direct.size / 5 + 1
                for (first in direct.indices step step) parts.write(fetch(url, "bytes=$first-${first + step - 1}"))
                assertEquals(sha(direct), sha(parts.toByteArray()))

                assertEquals("h264", run("ffprobe", "-v", "error", "-select_streams", "v:0", "-show_entries", "stream=codec_name", "-of", "csv=p=0", url))
                // Alles decoderen, en vanaf het midden beginnen zoals de tv bij doorspoelen.
                assertEquals("", run("ffmpeg", "-v", "error", "-i", url, "-f", "null", "-"))
                assertEquals("", run("ffmpeg", "-v", "error", "-ss", "30", "-i", url, "-t", "3", "-f", "null", "-"))
            }
        }
    }

    private fun run(vararg command: String): String {
        val process = runCatching { ProcessBuilder(*command).redirectErrorStream(true).start() }.getOrNull()
        assumeTrue("${command[0]} niet gevonden", process != null)
        val output = process!!.inputStream.bufferedReader().readText().trim()
        check(process.waitFor(60, TimeUnit.SECONDS) && process.exitValue() == 0) { output }
        return output
    }
}
