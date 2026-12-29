package nl.nasi.app.data.backup

import android.content.Context
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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

/** Verder weg dan dit kan de avondronde alleen staan als de klok verzet is. */
private const val TOO_FAR_MS = 26L * 60 * 60 * 1000

/** [next] is wanneer het wachtende werk aan de beurt is; Long.MAX_VALUE als dat niet bekend is. */
fun isTooFar(next: Long, now: Long): Boolean = next != Long.MAX_VALUE && next - now > TOO_FAR_MS

/** Waar een handmatige back-up op dit moment op wacht. */
enum class ManualBackup { IDLE, STARTING, SEARCHING, WAITING_WIFI, RETRY }

/** Vertaalt de stand van het werk; [state] is null als er geen werk is. */
fun manualState(state: WorkInfo.State?, attempts: Int, onWifi: Boolean): ManualBackup = when (state) {
    WorkInfo.State.RUNNING -> ManualBackup.SEARCHING
    WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> when {
        !onWifi -> ManualBackup.WAITING_WIFI
        state == WorkInfo.State.BLOCKED -> ManualBackup.IDLE
        attempts > 0 -> ManualBackup.RETRY
        else -> ManualBackup.STARTING
    }
    else -> ManualBackup.IDLE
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
            .setInputData(
                workDataOf(
                    BackupWorker.NIGHTLY to true,
                    BackupWorker.HOUR to settings.hour,
                    BackupWorker.MINUTE to settings.minute,
                ),
            )
            .build()
        work.enqueueUniqueWork(NIGHTLY, policy, request)
    }

    /** Zorgt dat er een avondronde gepland staat; een die door de klok veel te ver weg staat opnieuw. Blokkeert. */
    fun keepPlanned(settings: BackupSettings) {
        val now = System.currentTimeMillis()
        val lost = infos().any { it.state == WorkInfo.State.ENQUEUED && isTooFar(it.nextScheduleTimeMillis, now) }
        nightly(settings, if (lost) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP)
    }

    /** Na een ronde de volgende erachter; staat er al een te wachten, dan niet nog een. Blokkeert. */
    fun append(settings: BackupSettings) {
        if (infos().none { it.state == WorkInfo.State.BLOCKED }) {
            nightly(settings, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }
    }

    private fun infos(): List<WorkInfo> = work.getWorkInfosForUniqueWork(NIGHTLY).get()

    /**
     * Is er al wifi ([onWifi]), dan zonder netwerkvoorwaarde: de runner kijkt zelf. Een lopende ronde blijft;
     * een poging die wacht begint opnieuw. Blokkeert.
     */
    fun now(onWifi: Boolean) {
        val builder = OneTimeWorkRequestBuilder<BackupWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
        if (!onWifi) builder.setConstraints(constraints(sparingBattery = false))
        val running = work.getWorkInfosForUniqueWork(NOW).get().any { it.state == WorkInfo.State.RUNNING }
        val policy = if (running) ExistingWorkPolicy.KEEP else ExistingWorkPolicy.REPLACE
        work.enqueueUniqueWork(NOW, policy, builder.build())
    }

    /** Hoe het met de ronde van [now] staat. */
    fun manual(): Flow<ManualBackup> = work.getWorkInfosForUniqueWorkFlow(NOW).map { infos ->
        val info = infos.firstOrNull { !it.state.isFinished }
        manualState(info?.state, info?.runAttemptCount ?: 0, onWifi(context))
    }

    fun cancel() {
        work.cancelUniqueWork(NIGHTLY)
        work.cancelUniqueWork(NOW)
    }

    private fun constraints(sparingBattery: Boolean): Constraints {
        val wifi = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            // Met Tailscale aan loopt wifi via een VPN; de Builder eist standaard "geen VPN".
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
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
