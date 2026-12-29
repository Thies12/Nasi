package nl.nasi.app.cast

import android.content.Context
import android.net.nsd.NsdServiceInfo
import nl.nasi.link.Link
import java.net.Inet4Address
import java.net.InetAddress

/** Een gevonden Nasi TV. [key] is zijn vaste nummer, waaronder de sleutel bewaard wordt. */
data class FoundTv(val key: String, val name: String, val host: InetAddress?, val hostName: String, val port: Int) {
    val id: String get() = "nasi:$key"
}

/** Zoekt Nasi TV's op het netwerk, alleen zolang de keuzelijst open staat. Meldt op de main thread. */
class TvDiscovery(context: Context, private val onChanged: (List<FoundTv>) -> Unit) {
    private val found = LinkedHashMap<String, FoundTv>()
    private val search = NsdSearch(context, Link.SERVICE_TYPE, ::note) { if (found.remove(it) != null) publish() }
    private var searching = false

    fun start() {
        if (searching) return
        searching = true
        found.clear()
        publish()
        search.start()
    }

    fun stop() {
        searching = false
        search.stop()
    }

    /** Eerder gevonden, ook nadat het zoeken stopte. */
    fun find(id: String): FoundTv? = found.values.firstOrNull { it.id == id }

    /** Alleen IPv4: de telefoon geeft zijn bestanden ook op zo'n adres. */
    private fun note(info: NsdServiceInfo, addresses: List<InetAddress>) {
        val host = addresses.firstOrNull { it is Inet4Address } ?: return
        val key = info.attributes["id"]?.let { String(it) }?.takeIf { it.length in 8..64 } ?: return
        val name = info.serviceName.removePrefix("Nasi ").ifBlank { "tv" }
        found[info.serviceName] = FoundTv(key, name, host, host.hostAddress.orEmpty(), info.port)
        publish()
    }

    private fun publish() = onChanged(found.values.distinctBy { it.key })
}
