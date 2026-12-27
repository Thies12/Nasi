package nl.nasi.app.data.transfer

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.nasi.app.NasiApp

/** Werkt de wachtrij één voor één af. */
class TransferWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    private val manager get() = (applicationContext as NasiApp).container.transferManager
    private val notifications = TransferNotifications(context)

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        var outcome: Result = Result.success()
        while (!isStopped) {
            val next = manager.nextWaiting() ?: break
            show(next)
            val retryLater = manager.execute(next, ::showInBackground) { isStopped }
            if (retryLater) {
                outcome = Result.retry()
                break
            }
        }
        outcome
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = notifications.foregroundInfo(null)

    /** Vanuit de achtergrond mag Android een voorgronddienst weigeren; dan gaan we gewoon door. */
    private suspend fun show(transfer: Transfer) {
        runCatching { setForeground(notifications.foregroundInfo(transfer)) }
    }

    private fun showInBackground(transfer: Transfer) {
        runCatching { setForegroundAsync(notifications.foregroundInfo(transfer)) }
    }
}
