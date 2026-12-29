package nl.nasi.app.cast.sonos

import java.net.Inet4Address
import java.net.InetAddress

private val DOTTED = Regex("""(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})""")

/** Alleen adressen uit het eigen huis: 10.x, 172.16-31.x, 192.168.x en 169.254.x. */
fun isPrivateAddress(address: InetAddress): Boolean =
    address is Inet4Address && (address.isSiteLocalAddress || address.isLinkLocalAddress)

/** Alleen een adres in cijfers; een naam wordt nooit opgezocht. */
fun literalAddress(host: String): InetAddress? {
    val parts = DOTTED.matchEntire(host)?.groupValues?.drop(1)?.map { it.toInt() } ?: return null
    if (parts.any { it > 255 }) return null
    return InetAddress.getByAddress(ByteArray(4) { parts[it].toByte() })
}
