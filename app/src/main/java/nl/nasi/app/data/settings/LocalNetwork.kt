package nl.nasi.app.data.settings

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address

/** Het thuisnetwerk van dit apparaat, voor NasFinder. */
object LocalNetwork {
    /** Bijvoorbeeld "192.168.1", of null zonder wifi of netwerkkabel. */
    fun subnetPrefix(context: Context): String? {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        @Suppress("DEPRECATION")
        val local = manager.allNetworks.filter { network ->
            val capabilities = manager.getNetworkCapabilities(network) ?: return@filter false
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        }
        val address = local.asSequence()
            .flatMap { manager.getLinkProperties(it)?.linkAddresses.orEmpty() }
            .map { it.address }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress }
        return address?.hostAddress?.substringBeforeLast('.')
    }
}
