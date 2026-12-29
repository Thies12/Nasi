package nl.nasi.app.cast.sonos

import java.io.Closeable
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** Een nepspeaker voor de tests: onthoudt wat gevraagd is; de test zet zelf de toestand. */
class FakeSpeaker : Closeable {
    private val socket = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
    val port get() = socket.localPort
    val actions = CopyOnWriteArrayList<String>()

    @Volatile var uri = ""
    @Volatile var next = ""
    @Volatile var state = "STOPPED"
    @Volatile var seconds = 0
    @Volatile var volume = 20

    /** Een echte Sonos zegt hier vaak 0:00:00. */
    @Volatile var length = "0:01:00"
    @Volatile var metadata = ""

    /** Adressen die hij weigert. */
    @Volatile var refuses: (String) -> Boolean = { false }

    init {
        thread(isDaemon = true) {
            while (!socket.isClosed) runCatching { socket.accept().use { serve(it) } }
        }
    }

    private fun serve(client: java.net.Socket) {
        val input = client.getInputStream()
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) head.append(input.read().also { check(it >= 0) }.toChar())
        val length = head.lines().first { it.startsWith("Content-Length") }.substringAfter(':').trim().toInt()
        val body = ByteArray(length)
        var filled = 0
        while (filled < length) filled += input.read(body, filled, length - filled)
        val root = parseXml(String(body))!!
        val call = root.descendants("Body").single().children().single()
        val arguments = call.children().associate { it.localTag to it.textContent }
        if (!call.localTag.startsWith("Get")) actions += call.localTag
        val values = answer(call.localTag, arguments)
        val status = if (values == null) "500 Error" else "200 OK"
        val inside = if (values == null) {
            "<s:Fault><detail><UPnPError><errorCode>714</errorCode></UPnPError></detail></s:Fault>"
        } else {
            values.entries.joinToString("", "<u:${call.localTag}Response xmlns:u=\"x\">", "</u:${call.localTag}Response>") {
                "<${it.key}>${escapeXml(it.value)}</${it.key}>"
            }
        }
        val reply = "<s:Envelope xmlns:s=\"x\"><s:Body>$inside</s:Body></s:Envelope>".toByteArray()
        client.getOutputStream().run {
            write("HTTP/1.1 $status\r\nContent-Length: ${reply.size}\r\n\r\n".toByteArray())
            write(reply)
            flush()
        }
    }

    private fun answer(action: String, arguments: Map<String, String>): Map<String, String>? {
        when (action) {
            "SetAVTransportURI" -> {
                val wanted = arguments.getValue("CurrentURI")
                if (refuses(wanted)) return null
                uri = wanted
                metadata = arguments.getValue("CurrentURIMetaData")
                next = ""
                seconds = 0
                state = "STOPPED"
            }
            "SetNextAVTransportURI" -> next = arguments.getValue("NextURI")
            "Play" -> state = "PLAYING"
            "Pause" -> state = "PAUSED_PLAYBACK"
            "Stop" -> state = "STOPPED"
            "Seek" -> seconds = (parseClock(arguments.getValue("Target")) / 1000).toInt()
            "SetGroupVolume" -> volume = arguments.getValue("DesiredVolume").toInt()
            "GetGroupVolume" -> return mapOf("CurrentVolume" to "$volume")
            "GetPositionInfo" -> return mapOf(
                "TrackURI" to uri, "RelTime" to formatClock(seconds * 1000L), "TrackDuration" to length,
            )
            "GetTransportInfo" -> return mapOf("CurrentTransportState" to state, "CurrentTransportStatus" to "OK")
        }
        return emptyMap()
    }

    override fun close() = socket.close()
}
