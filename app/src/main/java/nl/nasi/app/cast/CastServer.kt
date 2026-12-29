package nl.nasi.app.cast

import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

private const val MAX_CONNECTIONS = 8
private const val MAX_HEADER_BYTES = 8 * 1024
private const val TIMEOUT_MS = 15_000
private const val CHUNK_SIZE = 256 * 1024
private const val TOKEN_BYTES = 24

/**
 * Heel kleine HTTP-server voor de tv of speaker. Geeft alleen wat met [add] is aangemeld, op een adres met een
 * willekeurige code, en alleen aan apparaten in hetzelfde subnet. Schrijft niets in een logboek.
 */
class CastServer(
    private val address: InetAddress,
    private val prefixLength: Int,
    /** Alleen dit apparaat (een Nasi TV) mag iets ophalen; null is het hele subnet. */
    private val only: InetAddress? = null,
    port: Int = 0,
) : Closeable {
    private val socket = ServerSocket(port, MAX_CONNECTIONS, address)
    private val items = ConcurrentHashMap<String, CastContent>()
    private val clients = ConcurrentHashMap.newKeySet<Socket>()
    private val random = SecureRandom()
    private val workers = ThreadPoolExecutor(0, MAX_CONNECTIONS, 30, TimeUnit.SECONDS, SynchronousQueue())

    val port: Int get() = socket.localPort

    init {
        thread(isDaemon = true, name = "cast-server") { acceptLoop() }
    }

    /** Meldt iets aan en geeft het adres voor de tv. Sonos wil een [extension] achter het adres. */
    fun add(content: CastContent, extension: String? = null): String {
        val token = ByteArray(TOKEN_BYTES).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        items[token] = content
        val suffix = extension?.let { ".$it" }.orEmpty()
        return "http://${address.hostAddress}:$port/$token$suffix"
    }

    fun forgetAll() = items.clear()

    override fun close() {
        items.clear()
        runCatching { socket.close() }
        clients.forEach { runCatching { it.close() } }
        workers.shutdownNow()
    }

    private fun acceptLoop() {
        while (!socket.isClosed) {
            val client = try {
                socket.accept()
            } catch (_: IOException) {
                continue
            }
            val from = client.inetAddress
            if (!inSubnet(from, address, prefixLength) || (only != null && from != only)) {
                runCatching { client.close() }
                continue
            }
            clients += client
            try {
                workers.execute { serve(client) }
            } catch (_: RuntimeException) {
                // Te druk of net gestopt.
                clients -= client
                runCatching { client.close() }
            }
        }
    }

    private fun serve(client: Socket) {
        try {
            client.use {
                it.soTimeout = TIMEOUT_MS
                val request = readRequest(it.getInputStream()) ?: return
                respond(request, it.getOutputStream())
            }
        } catch (_: Exception) {
            // De tv haakte af of de NAS viel weg: de verbinding sluit, meer niet.
        } finally {
            clients -= client
        }
    }

    private class Request(val method: String, val path: String, val range: String?)

    private fun readRequest(input: InputStream): Request? {
        val header = StringBuilder()
        val deadline = System.nanoTime() + TIMEOUT_MS * 1_000_000L
        while (!header.endsWith("\r\n\r\n")) {
            val next = input.read()
            if (next < 0 || header.length >= MAX_HEADER_BYTES || System.nanoTime() > deadline) return null
            header.append(next.toChar())
        }
        val lines = header.split("\r\n")
        val first = lines[0].split(" ")
        if (first.size != 3) return null
        val range = lines.firstOrNull { it.startsWith("Range:", ignoreCase = true) }?.substringAfter(':')?.trim()
        return Request(first[0], first[1], range)
    }

    /**
     * De code staat vooraan; wat er na een punt of schuine streep komt (een naam) doet niet mee. Vergelijkt
     * elke code volledig, zodat de tijd niets verraadt.
     */
    private fun find(path: String): CastContent? {
        val wanted = path.removePrefix("/").substringBefore('/').substringBefore('.').toByteArray()
        var found: CastContent? = null
        for ((token, content) in items) {
            if (MessageDigest.isEqual(token.toByteArray(), wanted)) found = content
        }
        return found
    }

    private fun respond(request: Request, output: OutputStream) {
        val head = request.method == "HEAD"
        val content = if (head || request.method == "GET") find(request.path) else null
        val reader = content?.let { runCatching { it.open() }.getOrNull() } ?: return notFound(output)
        reader.use {
            when (val range = parseRange(request.range, it.size)) {
                ByteRange.Unsatisfiable ->
                    writeHead(output, "416 Range Not Satisfiable", 0, "Content-Range: bytes */${it.size}")
                ByteRange.Whole -> {
                    writeHead(output, "200 OK", it.size, "Content-Type: ${content.mimeType}")
                    if (!head) copy(it, 0, it.size, output)
                }
                is ByteRange.Part -> {
                    writeHead(
                        output, "206 Partial Content", range.length,
                        "Content-Type: ${content.mimeType}",
                        "Content-Range: bytes ${range.first}-${range.last}/${it.size}",
                    )
                    if (!head) copy(it, range.first, range.length, output)
                }
            }
        }
        output.flush()
    }

    private fun notFound(output: OutputStream) {
        writeHead(output, "404 Not Found", 0)
        output.flush()
    }

    private fun writeHead(output: OutputStream, status: String, length: Long, vararg extra: String) {
        val lines = listOf("HTTP/1.1 $status", "Content-Length: $length", "Accept-Ranges: bytes", "Connection: close")
        output.write((lines + extra).joinToString("\r\n", postfix = "\r\n\r\n").toByteArray(Charsets.US_ASCII))
    }

    private fun copy(reader: CastReader, start: Long, length: Long, output: OutputStream) {
        val buffer = ByteArray(minOf(CHUNK_SIZE.toLong(), length.coerceAtLeast(1)).toInt())
        var position = start
        var left = length
        while (left > 0) {
            val read = reader.read(position, buffer, minOf(buffer.size.toLong(), left).toInt())
            if (read <= 0) throw IOException("Bestand korter dan verwacht")
            output.write(buffer, 0, read)
            position += read
            left -= read
        }
    }
}

/** Zitten [client] en [server] in hetzelfde netwerk van [prefixLength] bits? */
fun inSubnet(client: InetAddress, server: InetAddress, prefixLength: Int): Boolean {
    val a = client.address
    val b = server.address
    if (a.size != b.size || prefixLength !in 1..b.size * 8) return false
    return (0 until prefixLength).all { bit ->
        val mask = 0x80 shr (bit % 8)
        (a[bit / 8].toInt() and mask) == (b[bit / 8].toInt() and mask)
    }
}
