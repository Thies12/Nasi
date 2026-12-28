package nl.nasi.app.data.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.nasi.app.NasiApp

private const val MAX_ATTEMPTS = 5

/** Voert de back-up uit en plant daarna de volgende avond. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val notifications = BackupNotifications(context)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val backup = (applicationContext as NasiApp).container.backup
        val nightly = inputData.getBoolean(NIGHTLY, false)
        val result = backup.run(nightly, { isStopped }) { progress ->
            // Vanuit de achtergrond mag Android een voorgronddienst weigeren; dan gaan we gewoon door.
            runCatching { setForegroundAsync(notifications.progress(progress)) }
        }
        if (result == RunResult.LATER && runAttemptCount < MAX_ATTEMPTS) return@withContext Result.retry()
        if (nightly && !isStopped) backup.planNext()
        Result.success()
    }

    companion object {
        const val NIGHTLY = "nightly"
    }
}
