package nl.nasi.app.data.backup

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import nl.nasi.app.MainActivity

private const val CHANNEL = "backup"
private const val PROGRESS_ID = 10
private const val DONE_ID = 11
private const val ASK_ID = 12

/** De meldingen van de fotoback-up. */
internal class BackupNotifications(private val context: Context) {
    private val manager get() = context.getSystemService(NotificationManager::class.java)

    fun progress(progress: BackupProgress): ForegroundInfo {
        val notification = builder("Foto's back-uppen")
            .setContentText("${progress.done + 1} van ${progress.total}")
            .setProgress(progress.total, progress.done, false)
            .setOngoing(true)
            .setSilent(true)
            .build()
        return ForegroundInfo(PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    fun done(count: Int) {
        val text = if (count == 1) "1 nieuwe foto staat op de NAS" else "$count nieuwe foto's staan op de NAS"
        show(DONE_ID, builder(text).setSilent(true).setContentIntent(open(false)).setAutoCancel(true).build())
    }

    fun ask(count: Int) {
        val text = if (count == 1) "1 foto is van je telefoon verwijderd. Mag die ook van de NAS weg?"
        else "$count foto's zijn van je telefoon verwijderd. Mogen ze ook van de NAS weg?"
        val review = open(true)
        val notification = builder("Fotoback-up")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(review)
            .addAction(0, "Bekijken", review)
            .setAutoCancel(true)
            .build()
        show(ASK_ID, notification)
    }

    fun cancelAsk() = manager.cancel(ASK_ID)

    fun cancelAll() = listOf(PROGRESS_ID, DONE_ID, ASK_ID).forEach { manager.cancel(it) }

    private fun show(id: Int, notification: Notification) = manager.notify(id, notification)

    private fun builder(title: String): NotificationCompat.Builder {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Fotoback-up", NotificationManager.IMPORTANCE_DEFAULT),
        )
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle(title)
            .setOnlyAlertOnce(true)
    }

    private fun open(review: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(MainActivity.EXTRA_REVIEW, review)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getActivity(context, if (review) 1 else 0, intent, flags)
    }
}
