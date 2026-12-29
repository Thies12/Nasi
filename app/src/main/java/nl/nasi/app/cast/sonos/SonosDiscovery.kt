package nl.nasi.app.cast.sonos

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.nasi.app.cast.NsdSearch
import nl.nasi.app.cast.findLanAddress
import java.net.Inet4Address
import java.net.InetAddress

private const val SERVICE = "_sonos._tcp"
private const val PORT = 1400

/**
 * Zoekt Sonos-groepen, alleen zolang de keuzelijst open staat: via mDNS, met SSDP erbij. Elke gevonden speaker
 * wordt gevraagd hoe de groepen zijn. [test] is de vaste speaker van een testversie. Meldt op de main thread.
 */
class SonosDiscovery(
    context: Context,
    private val main: CoroutineScope,
    private val http: SonosHttp,
    private val test: Pair<String, Int>?,
    private val onChanged: (List<SonosSpeaker>) -> Unit,
) {
    private val app = context.applicationContext
    private val found = LinkedHashMap<String, SonosSpeaker>()

    /** Adressen die al gevraagd zijn of in een antwoord genoemd werden. */
    private val asked = HashSet<String>()
    private var search: CoroutineScope? = null
    private val nsd = NsdSearch(app, SERVICE, { _, addresses -> look(addresses) }, {})

    fun start() {
        if (search != null) return
        found.clear()
        asked.clear()
        publish()
        val scope = CoroutineScope(main.coroutineContext + SupervisorJob(main.coroutineContext[Job]))
        search = scope
        nsd.start()
        test?.let { (host, port) -> literalAddress(host)?.let { probe(it, port, fixed = true) } }
        val own = findLanAddress(app)?.address ?: return
        scope.launch {
            withContext(Dispatchers.IO) {
                searchSsdp(own) { address, port -> scope.launch { probe(address, port) } }
            }
        }
    }

    fun stop() {
        search?.cancel()
        search = null
        nsd.stop()
    }

    /** Eerder gevonden, ook nadat het zoeken stopte. */
    fun find(id: String): SonosSpeaker? = found.values.firstOrNull { it.id == id }

    /** mDNS noemt een andere poort; de bediening zit altijd op 1400. */
    private fun look(addresses: List<InetAddress>) {
        val address = addresses.firstOrNull { it is Inet4Address && isPrivateAddress(it) } ?: return
        probe(address, PORT)
    }

    private fun probe(address: InetAddress, port: Int, fixed: Boolean = false) {
        val scope = search ?: return
        val host = address.hostAddress.orEmpty()
        if (!asked.add(host)) return
        scope.launch {
            val (groups, hosts) = withContext(Dispatchers.IO) { ask(SonosPlayer(http, address, port)) }
            asked += hosts
            groups.forEach { group ->
                // De nepspeaker is alleen via het opgegeven adres te bereiken.
                val speaker = if (fixed) group.copy(host = host, port = port) else group
                if (literalAddress(speaker.host)?.let(::isPrivateAddress) == true) found[speaker.uuid] = speaker
            }
            publish()
        }
    }

    private fun ask(player: SonosPlayer): Pair<List<SonosSpeaker>, Set<String>> {
        val topology = runCatching { player.topology() }.getOrNull()
        if (topology != null) return topology.groups to topology.hosts
        return listOfNotNull(runCatching { player.description() }.getOrNull()) to emptySet()
    }

    private fun publish() = onChanged(found.values.sortedBy { it.name })
}
