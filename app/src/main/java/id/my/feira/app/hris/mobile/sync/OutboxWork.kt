package id.my.feira.app.hris.mobile.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.math.min

object OutboxBackoff {
    private const val MIN_DELAY_MS = 30_000L
    private const val MAX_DELAY_MS = 6 * 60 * 60 * 1_000L

    fun delayMs(attempt: Int, jitterSeed: Int): Long {
        val exponent = attempt.coerceIn(0, 9)
        val base = min(MAX_DELAY_MS, MIN_DELAY_MS * (1L shl exponent))
        val jitter = ((jitterSeed.toLong() and 0x7fffffffL) % (base / 4 + 1))
        return min(MAX_DELAY_MS, base + jitter)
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
    fun enqueue(accountScope: String) {
        val workName = OutboxWorkName.forAccount(accountScope)
        val request = OneTimeWorkRequestBuilder<OutboxSyncWorker>()
            .setInputData(workDataOf(OutboxSyncWorker.ACCOUNT_SCOPE to accountScope))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(androidx.work.BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(workName)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            workName,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }
}

/**
 * A4 containment worker. It recovers abandoned leases only. Network submission remains
 * disabled until the synthetic operation adapter and authenticated session bridge pass tests.
 */
class OutboxSyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val scope = inputData.getString(ACCOUNT_SCOPE)?.takeIf { it.startsWith("usr_") }
            ?: return Result.failure()
        OutboxRepository.from(applicationContext).recoverExpiredLeases(scope, System.currentTimeMillis())
        return Result.success()
    }

    companion object { const val ACCOUNT_SCOPE = "account_scope" }
}
