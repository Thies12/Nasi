package nl.nasi.app.data.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.nasi.app.NasiApp
import java.util.concurrent.CancellationException

private const val MAX_ATTEMPTS = 5
private const val DEFAULT_HOUR = 21

/** Wat er na een ronde gebeurt. */
internal enum class AfterRound { RETRY, PLAN_NEXT, NOTHING }

/** Een avondronde eindigt altijd in opnieuw proberen of de volgende plannen, behalve als Android hem stopt. */
internal fun afterRound(result: RunResult, attempts: Int, nightly: Boolean, stopped: Boolean): AfterRound = when {
    result == RunResult.LATER && attempts < MAX_ATTEMPTS -> AfterRound.RETRY
    // Gestopt werk zet WorkManager zelf opnieuw klaar.
    nightly && !stopped -> AfterRound.PLAN_NEXT
    else -> AfterRound.NOTHING
}

/** Voert de back-up uit en plant daarna de volgende avond. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val notifications = BackupNotifications(context)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val backup = (applicationContext as NasiApp).container.backup
        val nightly = inputData.getBoolean(NIGHTLY, false)
        val result = try {
            backup.run(nightly, { isStopped }) { progress ->
                // Vanuit de achtergrond mag Android een voorgronddienst weigeren; dan gaan we gewoon door.
                runCatching { setForegroundAsync(notifications.progress(progress)) }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            // Ook bij te weinig geheugen of iets onverwachts mag de avondronde niet ophouden.
            RunResult.LATER
        }
        when (afterRound(result, runAttemptCount, nightly, isStopped)) {
            AfterRound.RETRY -> return@withContext Result.retry()
            AfterRound.PLAN_NEXT -> runCatching {
                backup.planNext(inputData.getInt(HOUR, DEFAULT_HOUR), inputData.getInt(MINUTE, 0))
            }
            AfterRound.NOTHING -> Unit
        }
        Result.success()
    }

    companion object {
        const val NIGHTLY = "nightly"
        const val HOUR = "hour"
        const val MINUTE = "minute"
    }
}
