package nl.nasi.app.data.transfer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import nl.nasi.app.R

/** De melding met voortgang en een knop om te annuleren. */
internal class TransferNotifications(private val context: Context) {

    fun foregroundInfo(transfer: Transfer?): ForegroundInfo =
        ForegroundInfo(ID, build(transfer), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)

    private fun build(transfer: Transfer?): Notification {
        createChannel()
        val builder = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle(context.getString(R.string.channel_transfers))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (transfer != null) describe(builder, transfer)
        return builder.build()
    }

    private fun describe(builder: NotificationCompat.Builder, transfer: Transfer) {
        val upload = transfer.direction == TransferDirection.UPLOAD
        val title = if (upload) R.string.notification_uploading else R.string.notification_downloading
        val percent = if (transfer.total > 0) (transfer.bytes * 100 / transfer.total).toInt() else 0
        builder.setContentTitle(context.getString(title, transfer.name))
            .setSmallIcon(if (upload) android.R.drawable.stat_sys_upload else android.R.drawable.stat_sys_download)
            .setProgress(100, percent, transfer.total <= 0)
            .addAction(0, context.getString(R.string.notification_cancel), cancelIntent(transfer.id))
    }

    private fun cancelIntent(id: String): PendingIntent {
        val intent = Intent(context, TransferCancelReceiver::class.java)
            .setData(Uri.parse("nasi-transfer:$id"))
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private fun createChannel() {
        val name = context.getString(R.string.channel_transfers)
        val channel = NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_LOW)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private companion object {
        const val CHANNEL = "transfers"
        const val ID = 1
    }
}
