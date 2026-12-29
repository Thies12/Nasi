package nl.nasi.app.cast

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import nl.nasi.app.MainActivity
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import nl.nasi.app.NasiApp
import nl.nasi.app.R

private const val CHANNEL = "cast"
private const val NOTIFICATION_ID = 41
private const val ACTION_TOGGLE = "nl.nasi.app.cast.TOGGLE"
private const val ACTION_STOP = "nl.nasi.app.cast.STOP"
private const val MAX_WAKE_MS = 12L * 60 * 60 * 1000

/**
 * Houdt de app, de wifi en de processor wakker zolang de tv bestanden bij de telefoon haalt. Bij een speaker
 * alleen zolang er muziek speelt.
 */
class CastService : Service() {
    private var wifiLock: WifiManager.WifiLock? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val scope = MainScope()
    private var watching = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val cast = (application as NasiApp).container.cast
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, notification(cast.state.value.deviceName),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        when (intent?.action) {
            ACTION_TOGGLE -> cast.togglePlay()
            ACTION_STOP -> {
                cast.disconnect()
                stopSelf()
            }
            else -> follow(cast)
        }
        if (cast.state.value.deviceName == null) stopSelf()
        return START_NOT_STICKY
    }

    private fun follow(cast: CastManager) {
        if (watching) return
        watching = true
        scope.launch {
            cast.state.map { !it.audioOnly || it.isPlaying }.distinctUntilChanged()
                .collect { busy -> if (busy) lock() else unlock() }
        }
    }

    @Suppress("DEPRECATION")
    private fun lock() {
        if (wakeLock != null) return
        wifiLock = applicationContext.getSystemService(WifiManager::class.java)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "nasi:cast")
            .apply { acquire() }
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nasi:cast")
            .apply { acquire(MAX_WAKE_MS) }
    }

    private fun unlock() {
        wifiLock?.takeIf { it.isHeld }?.release()
        wakeLock?.takeIf { it.isHeld }?.release()
        wifiLock = null
        wakeLock = null
    }

    override fun onDestroy() {
        scope.cancel()
        unlock()
        super.onDestroy()
    }

    private fun notification(device: String?): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Casten", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Speelt op ${device ?: "de tv"}")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(0, "Pauze of verder", action(ACTION_TOGGLE))
            .addAction(0, "Stoppen", action(ACTION_STOP))
            .build()
    }

    private fun action(name: String): PendingIntent = PendingIntent.getService(
        this, 0, Intent(this, CastService::class.java).setAction(name), PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        fun start(context: Context) {
            // Mag Android dit nu niet (app op de achtergrond), dan spelen we door zonder melding.
            runCatching { ContextCompat.startForegroundService(context, Intent(context, CastService::class.java)) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CastService::class.java))
        }
    }
}
