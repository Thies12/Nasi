package nl.nasi.app.cast

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.InetAddress

data class LanAddress(val address: InetAddress, val prefixLength: Int)

/** Het eigen adres op wifi of netwerkkabel. Nooit mobiel of VPN; null als er geen thuisnetwerk is. */
@Suppress("DEPRECATION")
fun findLanAddress(context: Context): LanAddress? {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    return manager.allNetworks.firstNotNullOfOrNull { network ->
        val capabilities = manager.getNetworkCapabilities(network)
        val local = capabilities != null &&
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
            (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        if (!local) return@firstNotNullOfOrNull null
        manager.getLinkProperties(network)?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address && it.address.isSiteLocalAddress }
            ?.let { LanAddress(it.address, it.prefixLength) }
    }
}
