package nl.nasi.app.cast

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import nl.nasi.link.Link
import java.net.Inet4Address
import java.net.InetAddress

/** Een gevonden Nasi TV. [key] is zijn vaste nummer, waaronder de sleutel bewaard wordt. */
data class FoundTv(val key: String, val name: String, val host: InetAddress?, val hostName: String, val port: Int) {
    val id: String get() = "nasi:$key"
}

/** Zoekt Nasi TV's op het netwerk, alleen zolang de keuzelijst open staat. Meldt op de main thread. */
class TvDiscovery(context: Context, private val onChanged: (List<FoundTv>) -> Unit) {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val found = LinkedHashMap<String, FoundTv>()
    private var listener: NsdManager.DiscoveryListener? = null

    /** Voor Android 14: oplossen kan maar één tegelijk. */
    private val waiting = ArrayDeque<NsdServiceInfo>()
    private var resolving = false
    private val watching = HashMap<String, NsdManager.ServiceInfoCallback>()

    fun start() {
        if (listener != null) return
        found.clear()
        publish()
        val next = discoveryListener()
        runCatching { nsd.discoverServices(Link.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, next) }
            .onSuccess { listener = next }
    }

    fun stop() {
        listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        listener = null
        waiting.clear()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            watching.values.forEach { runCatching { nsd.unregisterServiceInfoCallback(it) } }
        }
        watching.clear()
    }

    /** Eerder gevonden, ook nadat het zoeken stopte. */
    fun find(id: String): FoundTv? = found.values.firstOrNull { it.id == id }

    private fun discoveryListener() = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(type: String) = Unit
        override fun onDiscoveryStopped(type: String) = Unit
        override fun onStartDiscoveryFailed(type: String, error: Int) = Unit
        override fun onStopDiscoveryFailed(type: String, error: Int) = Unit
        override fun onServiceFound(info: NsdServiceInfo) {
            main.post { if (listener === this) look(info) }
        }
        override fun onServiceLost(info: NsdServiceInfo) {
            main.post { if (found.remove(info.serviceName) != null) publish() }
        }
    }

    private fun look(info: NsdServiceInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return watch(info)
        waiting.addLast(info)
        resolveNext()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun watch(info: NsdServiceInfo) {
        if (info.serviceName in watching) return
        val callback = object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(error: Int) = Unit
            override fun onServiceInfoCallbackUnregistered() = Unit
            override fun onServiceLost() {
                if (found.remove(info.serviceName) != null) publish()
            }
            override fun onServiceUpdated(updated: NsdServiceInfo) = note(updated, updated.hostAddresses)
        }
        runCatching { nsd.registerServiceInfoCallback(info, { main.post(it) }, callback) }
            .onSuccess { watching[info.serviceName] = callback }
    }

    @Suppress("DEPRECATION")
    private fun resolveNext() {
        if (resolving) return
        val info = waiting.removeFirstOrNull() ?: return
        resolving = true
        val done = object : NsdManager.ResolveListener {
            override fun onResolveFailed(failed: NsdServiceInfo, error: Int) {
                main.post { finished() }
            }
            override fun onServiceResolved(resolved: NsdServiceInfo) {
                main.post {
                    note(resolved, listOfNotNull(resolved.host))
                    finished()
                }
            }
        }
        runCatching { nsd.resolveService(info, done) }.onFailure { resolving = false }
    }

    private fun finished() {
        resolving = false
        resolveNext()
    }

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
