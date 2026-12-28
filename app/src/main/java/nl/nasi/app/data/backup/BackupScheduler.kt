package nl.nasi.app.data.backup

import android.content.Context
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.concurrent.TimeUnit

/** De eerstvolgende keer na [now] dat het [hour]:[minute] is. */
fun nextRun(now: Long, hour: Int, minute: Int): Long {
    val next = GregorianCalendar().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    // Vlak voor of op het moment zelf is de volgende pas morgen.
    if (next.timeInMillis <= now + 60_000) next.add(Calendar.DAY_OF_MONTH, 1)
    return next.timeInMillis
}

/** Plant de back-up: elke avond één keer, of nu meteen; altijd alleen over wifi. */
internal class BackupScheduler(private val context: Context) {
    private val work get() = WorkManager.getInstance(context)

    fun nightly(settings: BackupSettings, policy: ExistingWorkPolicy) {
        val now = System.currentTimeMillis()
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setInitialDelay(nextRun(now, settings.hour, settings.minute) - now, TimeUnit.MILLISECONDS)
            .setConstraints(constraints(sparingBattery = true))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .setInputData(workDataOf(BackupWorker.NIGHTLY to true))
            .build()
        work.enqueueUniqueWork(NIGHTLY, policy, request)
    }

    fun now() {
        val request = OneTimeWorkRequestBuilder<BackupWorker>()
            .setConstraints(constraints(sparingBattery = false))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        work.enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, request)
    }

    fun cancel() {
        work.cancelUniqueWork(NIGHTLY)
        work.cancelUniqueWork(NOW)
    }

    private fun constraints(sparingBattery: Boolean): Constraints {
        val wifi = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            .build()
        return Constraints.Builder()
            .setRequiredNetworkRequest(wifi, NetworkType.UNMETERED)
            .setRequiresBatteryNotLow(sparingBattery)
            .build()
    }

    private companion object {
        const val NIGHTLY = "nasi-backup"
        const val NOW = "nasi-backup-now"
    }
}
