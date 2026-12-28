package nl.nasi.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Na opstarten en na een update meteen weer klaarstaan. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val wanted = intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (wanted) TvService.start(context)
    }
}
