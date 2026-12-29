package nl.nasi.app.cast.sonos

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.net.URI

private const val TARGET = "urn:schemas-upnp-org:device:ZonePlayer:1"
private const val SEARCH_MS = 3_000L
private const val QUESTION = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n" +
    "MAN: \"ssdp:discover\"\r\nMX: 1\r\nST: $TARGET\r\n\r\n"

/** De poort van de speaker uit een SSDP-antwoord, als het er een is en het adres bij de afzender hoort. */
internal fun ssdpPort(answer: String, from: String): Int? {
    if (TARGET !in answer) return null
    val location = answer.lines().firstOrNull { it.startsWith("LOCATION:", true) }?.substringAfter(':')?.trim()
    val place = location?.let { runCatching { URI(it) }.getOrNull() } ?: return null
    return place.port.takeIf { place.host == from && it > 0 }
}

/** Vraagt op het netwerk wie een Sonos is. Blokkeert een paar seconden; fouten betekenen: niets gevonden. */
internal fun searchSsdp(own: InetAddress, found: (InetAddress, Int) -> Unit) {
    runCatching {
        DatagramSocket(InetSocketAddress(own, 0)).use { socket ->
            val data = QUESTION.toByteArray()
            val group = InetSocketAddress(InetAddress.getByName("239.255.255.250"), 1900)
            repeat(2) { socket.send(DatagramPacket(data, data.size, group)) }
            socket.soTimeout = 500
            val until = System.nanoTime() + SEARCH_MS * 1_000_000
            val buffer = ByteArray(2048)
            while (System.nanoTime() < until) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                }
                val from = packet.address
                if (!isPrivateAddress(from)) continue
                val answer = String(packet.data, 0, packet.length)
                ssdpPort(answer, from.hostAddress.orEmpty())?.let { found(from, it) }
            }
        }
    }
}
