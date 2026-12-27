package nl.nasi.app.data.media

import android.content.Context
import android.net.ConnectivityManager
import android.os.PowerManager
import nl.nasi.app.data.index.TagPermit

/** Niet in batterijbesparing; de achtergrondronde alleen op een onbeperkt netwerk en als het stil is. */
fun tagPermit(context: Context, enabled: Boolean, busy: Boolean): TagPermit {
    if (!enabled || context.getSystemService(PowerManager::class.java).isPowerSaveMode) return TagPermit.NONE
    val metered = context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered
    return if (metered || busy) TagPermit.ON_SCREEN else TagPermit.ALL
}
