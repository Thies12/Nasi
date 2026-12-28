package nl.nasi.tv.logic

import java.net.InetAddress
import java.net.URI

/** Alleen http(s) van het adres van de aangemelde telefoon zelf; [extra] is er alleen in testversies. */
fun urlAllowed(url: String, phone: String?, extra: Set<String> = emptySet()): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.rawUserInfo != null) return false
    val host = uri.host?.removeSurrounding("[", "]") ?: return false
    // Geen namen opzoeken: het adres moet letterlijk hetzelfde zijn.
    return host == phone?.substringBefore('%') || host in extra
}

/** De testversie mag ook via de eigen loopback (adb reverse) ophalen. */
fun extraHosts(debug: Boolean): Set<String> = if (debug) setOf("127.0.0.1") else emptySet()

/** Zelfde netwerk van [prefix] bits? Loopback alleen als [loopback] mag. */
fun peerAllowed(peer: InetAddress, local: InetAddress, prefix: Int?, loopback: Boolean): Boolean {
    if (peer.isLoopbackAddress) return loopback
    val a = peer.address
    val b = local.address
    if (prefix == null || a.size != b.size || prefix !in 1..b.size * 8) return false
    return (0 until prefix).all { bit ->
        val mask = 0x80 shr (bit % 8)
        (a[bit / 8].toInt() and mask) == (b[bit / 8].toInt() and mask)
    }
}

enum class Takeover { FIRST, SAME_PHONE, OTHER_PHONE }

/** Wat betekent een nieuw aangemelde telefoon voor wat er al speelt? */
fun takeover(active: String?, next: String): Takeover = when (active) {
    null -> Takeover.FIRST
    next -> Takeover.SAME_PHONE
    else -> Takeover.OTHER_PHONE
}

fun startIndex(index: Int, size: Int): Int = index.coerceIn(0, (size - 1).coerceAtLeast(0))

/** Tien seconden heen of terug, binnen het bestand. */
fun skipTo(positionMs: Long, durationMs: Long, deltaMs: Long): Long {
    val target = (positionMs + deltaMs).coerceAtLeast(0)
    return if (durationMs > 0) target.coerceAtMost(durationMs) else target
}

/** Het oor hoort geen rechte lijn: in het kwadraat voelt de schuif gelijkmatig. */
fun gainOf(volume: Float): Float = volume.coerceIn(0f, 1f).let { it * it }
