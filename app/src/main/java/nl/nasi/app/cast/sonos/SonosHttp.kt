package nl.nasi.app.cast.sonos

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

private const val CONNECT_MS = 3_000
private const val READ_MS = 10_000
private const val TOTAL_MS = 15_000L
private const val MAX_REPLY = MAX_XML * 2

class HttpReply(val status: Int, val body: String)

/**
 * Heel kleine HTTP-client voor de speaker, die alleen onversleuteld praat. Een eigen socket, zodat de rest van
 * de app onversleuteld verkeer verboden houdt. Alleen naar adressen die [allowed] zijn, met een grens aan tijd
 * en grootte. Schrijft niets in een logboek. [bind] is het eigen wifi-adres.
 */
class SonosHttp(
    private val allowed: (InetAddress) -> Boolean = ::isPrivateAddress,
    private val bind: () -> InetAddress? = { null },
) {
    fun request(
        host: InetAddress,
        port: Int,
        path: String,
        headers: List<String> = emptyList(),
        body: String? = null,
    ): HttpReply {
        if (!allowed(host)) throw IOException("Geen adres in huis")
        Socket().use { socket ->
            bind()?.let { socket.bind(InetSocketAddress(it, 0)) }
            socket.connect(InetSocketAddress(host, port), CONNECT_MS)
            socket.soTimeout = READ_MS
            val data = body?.toByteArray() ?: ByteArray(0)
            val head = buildList {
                add("${if (body == null) "GET" else "POST"} $path HTTP/1.1")
                add("Host: ${host.hostAddress}:$port")
                add("Connection: close")
                if (body != null) add("Content-Length: ${data.size}")
                addAll(headers)
            }.joinToString("\r\n", postfix = "\r\n\r\n")
            socket.getOutputStream().apply {
                write(head.toByteArray(Charsets.US_ASCII))
                write(data)
                flush()
            }
            return read(socket.getInputStream())
        }
    }

    private fun read(input: InputStream): HttpReply {
        val deadline = System.nanoTime() + TOTAL_MS * 1_000_000
        val all = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            parseReply(all.toByteArray(), ended = false)?.let { return it }
            val count = input.read(buffer)
            if (count < 0) return parseReply(all.toByteArray(), ended = true) ?: throw IOException("Half antwoord")
            all.write(buffer, 0, count)
            if (all.size() > MAX_REPLY || System.nanoTime() > deadline) throw IOException("Antwoord te groot")
        }
    }
}

/** Null zolang het antwoord nog niet compleet is. Met [ended] is er niets meer te verwachten. */
internal fun parseReply(data: ByteArray, ended: Boolean): HttpReply? {
    // Een teken per byte, zodat de plekken kloppen.
    val text = String(data, Charsets.ISO_8859_1)
    val split = text.indexOf("\r\n\r\n")
    if (split < 0) return null
    val lines = text.substring(0, split).split("\r\n")
    val status = lines[0].split(" ").getOrNull(1)?.toIntOrNull() ?: return null
    fun header(name: String) = lines.firstOrNull { it.startsWith("$name:", true) }?.substringAfter(':')?.trim()
    val start = split + 4
    val body = if (header("Transfer-Encoding")?.equals("chunked", true) == true) {
        dechunk(data, start) ?: return null
    } else {
        val length = header("Content-Length")?.toIntOrNull()
        when {
            length == null -> if (ended) data.copyOfRange(start, data.size) else return null
            length < 0 || data.size - start < length -> return null
            else -> data.copyOfRange(start, start + length)
        }
    }
    return HttpReply(status, String(body, Charsets.UTF_8))
}

private fun dechunk(data: ByteArray, from: Int): ByteArray? {
    val result = ByteArrayOutputStream()
    var at = from
    while (true) {
        var end = at
        while (end + 1 < data.size && !(data[end] == '\r'.code.toByte() && data[end + 1] == '\n'.code.toByte())) end++
        if (end + 1 >= data.size) return null
        val size = String(data, at, end - at, Charsets.US_ASCII).substringBefore(';').trim().toIntOrNull(16)
        if (size == null || size < 0 || size > MAX_REPLY) return null
        if (size == 0) return result.toByteArray()
        if (end + 2 + size + 2 > data.size) return null
        result.write(data, end + 2, size)
        at = end + 2 + size + 2
    }
}
