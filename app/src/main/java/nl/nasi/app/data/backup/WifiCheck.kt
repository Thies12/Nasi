package nl.nasi.app.data.backup

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Waar als er nu over wifi (niet mobiel, niet per MB betaald) verstuurd wordt, ook met een VPN erover. */
fun onWifi(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val active = manager.getNetworkCapabilities(manager.activeNetwork ?: return false) ?: return false
    if (active.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return false
    val through = active.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        active.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    @Suppress("DEPRECATION")
    val wifi = manager.allNetworks.mapNotNull { manager.getNetworkCapabilities(it) }.any {
        it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
    return through && wifi
}
