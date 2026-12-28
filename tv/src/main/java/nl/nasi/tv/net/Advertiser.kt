package nl.nasi.tv.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import nl.nasi.link.Link

/** Meldt de tv op het netwerk, en opnieuw als het netwerk verandert. */
class Advertiser(context: Context, private val name: String, private val id: String, private val port: Int) {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var registration: NsdManager.RegistrationListener? = null
    private var addresses = ""

    private val network = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            val now = properties.linkAddresses.map { it.address.hostAddress }.sortedBy { it }.joinToString()
            if (now == addresses) return
            addresses = now
            register()
        }

        override fun onLost(network: Network) {
            addresses = ""
        }
    }

    fun start() {
        // Meldt ook meteen het huidige netwerk.
        runCatching { connectivity.registerDefaultNetworkCallback(network, main) }.onFailure { register() }
    }

    private fun register() {
        unregister()
        val info = NsdServiceInfo().apply {
            serviceName = name.take(60)
            serviceType = Link.SERVICE_TYPE
            port = this@Advertiser.port
            setAttribute("id", id)
            setAttribute("v", Link.VERSION.toString())
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(info: NsdServiceInfo, error: Int) = Unit
            override fun onServiceUnregistered(info: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo, error: Int) = Unit
        }
        runCatching { nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
            .onSuccess { registration = listener }
    }

    private fun unregister() {
        registration?.let { runCatching { nsd.unregisterService(it) } }
        registration = null
    }

    fun stop() {
        runCatching { connectivity.unregisterNetworkCallback(network) }
        unregister()
    }
}
