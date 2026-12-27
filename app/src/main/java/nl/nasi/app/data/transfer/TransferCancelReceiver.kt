package nl.nasi.app.data.transfer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import nl.nasi.app.NasiApp

/** De knop "Annuleren" in de melding. */
class TransferCancelReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.schemeSpecificPart ?: return
        (context.applicationContext as NasiApp).container.transferManager.cancel(id)
    }
}
