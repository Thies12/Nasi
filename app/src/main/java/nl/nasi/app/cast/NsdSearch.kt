package nl.nasi.app.cast

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import java.net.InetAddress

/** Zoekt met mDNS naar diensten van één [type] en lost ze op. Meldt op de main thread. */
class NsdSearch(
    context: Context,
    private val type: String,
    private val onFound: (NsdServiceInfo, List<InetAddress>) -> Unit,
    private val onLost: (String) -> Unit,
) {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var listener: NsdManager.DiscoveryListener? = null
    private val watching = HashMap<String, NsdManager.ServiceInfoCallback>()

    fun start() {
        if (listener != null) return
        val next = discoveryListener()
        runCatching { nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, next) }
            .onSuccess { listener = next }
    }

    fun stop() {
        listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        listener = null
        waiting.removeAll { it.first === this }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            watching.values.forEach { runCatching { nsd.unregisterServiceInfoCallback(it) } }
        }
        watching.clear()
    }

    private fun discoveryListener() = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(type: String) = Unit
        override fun onDiscoveryStopped(type: String) = Unit
        override fun onStartDiscoveryFailed(type: String, error: Int) = Unit
        override fun onStopDiscoveryFailed(type: String, error: Int) = Unit
        override fun onServiceFound(info: NsdServiceInfo) {
            main.post { if (listener === this) look(info) }
        }
        override fun onServiceLost(info: NsdServiceInfo) {
            main.post { onLost(info.serviceName) }
        }
    }

    private fun look(info: NsdServiceInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return watch(info)
        waiting.addLast(this to info)
        resolveNext()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun watch(info: NsdServiceInfo) {
        if (info.serviceName in watching) return
        val callback = object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(error: Int) = Unit
            override fun onServiceInfoCallbackUnregistered() = Unit
            override fun onServiceLost() = onLost(info.serviceName)
            override fun onServiceUpdated(updated: NsdServiceInfo) = onFound(updated, updated.hostAddresses)
        }
        runCatching { nsd.registerServiceInfoCallback(info, { main.post(it) }, callback) }
            .onSuccess { watching[info.serviceName] = callback }
    }

    @Suppress("DEPRECATION")
    private fun resolveNext() {
        if (resolving) return
        val (search, info) = waiting.removeFirstOrNull() ?: return
        resolving = true
        val done = object : NsdManager.ResolveListener {
            override fun onResolveFailed(failed: NsdServiceInfo, error: Int) {
                main.post { finished() }
            }
            override fun onServiceResolved(resolved: NsdServiceInfo) {
                main.post {
                    if (search.listener != null) search.onFound(resolved, listOfNotNull(resolved.host))
                    finished()
                }
            }
        }
        runCatching { search.nsd.resolveService(info, done) }.onFailure { resolving = false }
    }

    private fun finished() {
        resolving = false
        resolveNext()
    }

    private companion object {
        /** Voor Android 14: oplossen kan maar één tegelijk, ook over de zoekopdrachten heen. */
        val waiting = ArrayDeque<Pair<NsdSearch, NsdServiceInfo>>()
        var resolving = false
    }
}
