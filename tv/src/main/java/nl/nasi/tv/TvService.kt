package nl.nasi.tv

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import nl.nasi.tv.net.Advertiser
import nl.nasi.tv.net.TvKeys
import nl.nasi.tv.net.TvServer
import nl.nasi.tv.ui.MainActivity

private const val CHANNEL = "tv"
private const val NOTIFICATION_ID = 1

/** Staat altijd klaar voor de telefoon. Doet in rust niets: geen speler en geen wakelock. */
class TvService : Service() {
    private var controller: TvController? = null
    private var server: TvServer? = null
    private var advertiser: Advertiser? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        foreground(playing = false)
        val keys = TvKeys(this)
        val name = deviceName(this)
        TvHub.ui.value = TvHub.ui.value.copy(deviceName = name)
        val control = TvController(this, open = ::openScreen, onPlaying = ::foreground)
        controller = control
        TvHub.remote = control
        val started = runCatching { TvServer(keys, control) }.getOrNull() ?: return stopSelf()
        server = started
        advertiser = Advertiser(this, "Nasi $name", keys.installId, started.port).also { it.start() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        advertiser?.stop()
        server?.close()
        TvHub.remote = null
        controller?.release()
        super.onDestroy()
    }

    /** Zonder toestemming om over andere apps te tonen gebeurt er niets; staat de app open dan werkt alles. */
    private fun openScreen() {
        if (!Settings.canDrawOverlays(this)) return
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        runCatching { startActivity(intent) }
    }

    private fun foreground(playing: Boolean) {
        var type = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        if (playing) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type) }
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Klaar voor je telefoon", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Nasi TV staat klaar")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object {
        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, TvService::class.java)) }
        }

        fun deviceName(context: Context): String =
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
                ?.takeIf { it.isNotBlank() } ?: android.os.Build.MODEL
    }
}
