package nl.nasi.app.cast

import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.Socket
import java.net.URI

class CastServerTest {
    private val data = ByteArray(1000) { (it % 251).toByte() }
    private val server = CastServer(InetAddress.getByName("127.0.0.1"), 8)
    private val url = server.add(BytesContent("video/mp4") { data })
    private val path = URI(url).path

    private class Reply(val status: Int, val headers: Map<String, String>, val body: ByteArray)

    private fun request(line: String, vararg headers: String): Reply? = Socket("127.0.0.1", server.port).use { socket ->
        socket.soTimeout = 5000
        val text = (listOf(line) + headers).joinToString("\r\n", postfix = "\r\n\r\n")
        socket.getOutputStream().write(text.toByteArray())
        val all = runCatching { socket.getInputStream().readBytes() }.getOrDefault(ByteArray(0))
        if (all.isEmpty()) return null
        val raw = String(all, Charsets.ISO_8859_1)
        val end = raw.indexOf("\r\n\r\n")
        val lines = raw.substring(0, end).split("\r\n")
        Reply(
            lines[0].split(" ")[1].toInt(),
            lines.drop(1).associate { it.substringBefore(": ") to it.substringAfter(": ") },
            all.copyOfRange(end + 4, all.size),
        )
    }

    @After fun stop() = server.close()

    @Test fun parsesRanges() {
        assertEquals(ByteRange.Part(0, 9), parseRange("bytes=0-9", 100))
        assertEquals(ByteRange.Part(90, 99), parseRange("bytes=90-", 100))
        assertEquals(ByteRange.Part(95, 99), parseRange("bytes=-5", 100))
        assertEquals(ByteRange.Part(0, 99), parseRange("bytes=-500", 100))
        assertEquals(ByteRange.Part(50, 99), parseRange("bytes=50-99999999999999999999", 100))
        assertEquals(ByteRange.Unsatisfiable, parseRange("bytes=100-", 100))
        assertEquals(ByteRange.Unsatisfiable, parseRange("bytes=-0", 100))
        assertEquals(ByteRange.Whole, parseRange(null, 100))
        assertEquals(ByteRange.Whole, parseRange("bytes=0-1,5-6", 100))
        assertEquals(ByteRange.Whole, parseRange("bytes=9-2", 100))
        assertEquals(ByteRange.Whole, parseRange("items=0-1", 100))
    }

    @Test fun servesWholeFileWithHeaders() {
        val reply = request("GET $path HTTP/1.1")!!
        assertEquals(200, reply.status)
        assertEquals("video/mp4", reply.headers["Content-Type"])
        assertEquals("1000", reply.headers["Content-Length"])
        assertEquals("bytes", reply.headers["Accept-Ranges"])
        assertArrayEquals(data, reply.body)
    }

    @Test fun headHasNoBody() {
        val reply = request("HEAD $path HTTP/1.1")!!
        assertEquals(200, reply.status)
        assertEquals("1000", reply.headers["Content-Length"])
        assertEquals(0, reply.body.size)
    }

    @Test fun servesOnePart() {
        val reply = request("GET $path HTTP/1.1", "Range: bytes=10-19")!!
        assertEquals(206, reply.status)
        assertEquals("bytes 10-19/1000", reply.headers["Content-Range"])
        assertEquals("10", reply.headers["Content-Length"])
        assertArrayEquals(data.copyOfRange(10, 20), reply.body)
    }

    @Test fun refusesRangeOutsideFile() {
        val reply = request("GET $path HTTP/1.1", "Range: bytes=5000-")!!
        assertEquals(416, reply.status)
        assertEquals("bytes */1000", reply.headers["Content-Range"])
    }

    @Test fun everythingElseIsTheSame404() {
        val wrongToken = path.dropLast(1) + if (path.last() == '0') "1" else "0"
        val replies = listOf("GET /", "GET $wrongToken", "GET ${path}x", "GET /a/..$path", "POST $path", "PUT $path")
            .map { request("$it HTTP/1.1")!! }
        replies.forEach {
            assertEquals(404, it.status)
            assertEquals(0, it.body.size)
            assertEquals(replies[0].headers, it.headers)
        }
    }

    @Test fun linkWithExtensionOrNameWorks() {
        val link = URI(server.add(BytesContent("audio/mpeg") { data }, "mp3")).path
        assertTrue(link.endsWith(".mp3"))
        val token = link.removeSuffix(".mp3")
        listOf(link, "$token/liedje.mp3", token).forEach {
            assertEquals(it, 200, request("GET $it HTTP/1.1")!!.status)
        }
        assertEquals(206, request("GET $link HTTP/1.1", "Range: bytes=0-9")!!.status)
        assertEquals(200, request("HEAD $link HTTP/1.1")!!.status)
        listOf("${token.dropLast(1)}.mp3", "${token}0.mp3", "/liedje.mp3$token").forEach {
            assertEquals(it, 404, request("GET $it HTTP/1.1")!!.status)
        }
    }

    @Test fun tokensAreLongAndDifferent() {
        val other = URI(server.add(BytesContent("image/jpeg") { data })).path
        assertTrue(path.length - 1 >= 32)
        assertFalse(path == other)
    }

    @Test fun forgottenItemsAreGone() {
        server.forgetAll()
        assertEquals(404, request("GET $path HTTP/1.1")!!.status)
    }

    @Test fun hugeHeaderIsDropped() {
        assertNull(request("GET $path HTTP/1.1", "X: " + "a".repeat(20_000)))
    }

    @Test fun checksSubnet() {
        val server = InetAddress.getByName("192.168.1.20")
        assertTrue(inSubnet(InetAddress.getByName("192.168.1.200"), server, 24))
        assertFalse(inSubnet(InetAddress.getByName("192.168.2.20"), server, 24))
        assertFalse(inSubnet(InetAddress.getByName("127.0.0.1"), server, 24))
        assertFalse(inSubnet(InetAddress.getByName("::1"), server, 24))
        assertFalse(inSubnet(InetAddress.getByName("192.168.1.21"), server, 0))
    }

    @Test fun otherSubnetGetsNothing() {
        // Een server die alleen 127.0.0.1/32 toelaat, benaderd vanaf een ander loopback-adres.
        CastServer(InetAddress.getByName("127.0.0.1"), 32).use { strict ->
            val target = URI(strict.add(BytesContent("video/mp4") { data })).path
            val outsider = runCatching {
                Socket().use { socket ->
                    socket.bind(java.net.InetSocketAddress("127.0.0.2", 0))
                    socket.connect(java.net.InetSocketAddress("127.0.0.1", strict.port), 2000)
                    socket.soTimeout = 3000
                    socket.getOutputStream().write("GET $target HTTP/1.1\r\n\r\n".toByteArray())
                    socket.getInputStream().readBytes().size
                }
            }.getOrDefault(0)
            assertEquals(0, outsider)
        }
    }

    @Test fun stoppedServerRefuses() {
        val port = server.port
        server.close()
        assertTrue(runCatching { Socket("127.0.0.1", port).close() }.isFailure)
    }
}
