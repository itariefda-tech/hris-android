package id.my.feira.app.hris.mobile.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.math.min
import id.my.feira.app.hris.mobile.auth.MobileRuntime

object OutboxBackoff {
    private const val MIN_DELAY_MS = 30_000L
    private const val MAX_DELAY_MS = 6 * 60 * 60 * 1_000L

    fun delayMs(attempt: Int, jitterSeed: Int): Long {
        val exponent = attempt.coerceIn(0, 9)
        val base = min(MAX_DELAY_MS, MIN_DELAY_MS * (1L shl exponent))
        val jitter = ((jitterSeed.toLong() and 0x7fffffffL) % (base / 4 + 1))
        // Keep the row due by WorkManager's matching retry tick. Positive jitter
        // above that tick previously skipped the first retry and added another wait.
        return base - base / 4 + jitter
    }
}

object OutboxWorkName {
    fun forAccount(accountScope: String): String {
        require(accountScope.startsWith("usr_"))
        val digest = MessageDigest.getInstance("SHA-256").digest(accountScope.toByteArray())
        return "hris-outbox-${digest.take(8).joinToString("") { "%02x".format(it) }}"
    }
}

class OutboxWorkScheduler(private val context: Context) {
    fun enqueue(accountScope: String, initialDelaySeconds: Long = 0) {
        val workName = OutboxWorkName.forAccount(accountScope)
        val request = OneTimeWorkRequestBuilder<OutboxSyncWorker>()
            .setInputData(workDataOf(OutboxSyncWorker.ACCOUNT_SCOPE to accountScope))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(initialDelaySeconds, TimeUnit.SECONDS)
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(workName)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            workName,
            ExistingWorkPolicy.KEEP,
            request,
        )
        val recovery = PeriodicWorkRequestBuilder<OutboxSyncWorker>(15, TimeUnit.MINUTES)
            .setInputData(workDataOf(OutboxSyncWorker.ACCOUNT_SCOPE to accountScope))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            "$workName-recovery", ExistingPeriodicWorkPolicy.KEEP, recovery,
        )
    }
}

/**
 * Persistent account-bound delivery. Same event ID and payload survive retries/reboot.
 */
class OutboxSyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val scope = inputData.getString(ACCOUNT_SCOPE)?.takeIf { it.startsWith("usr_") }
            ?: return Result.failure()
        val runtime = MobileRuntime.from(applicationContext)
        return if (runtime.attendanceDelivery.drain(scope)) Result.retry() else Result.success()
    }

    companion object { const val ACCOUNT_SCOPE = "account_scope" }
}
