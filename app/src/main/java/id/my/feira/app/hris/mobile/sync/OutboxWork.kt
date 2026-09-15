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
import id.my.feira.app.hris.mobile.auth.MobileResult
import org.json.JSONObject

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
            ExistingWorkPolicy.APPEND_OR_REPLACE,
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
        if (runtime.auth.cachedBootstrap()?.accountReference != scope) return Result.success()
        val outbox = OutboxRepository.from(applicationContext)
        outbox.recoverExpiredLeases(scope, System.currentTimeMillis())
        // One claim at a time: a slow batch must not outlive leases on later rows.
        repeat(10) {
            val event = outbox.claimDue(scope, System.currentTimeMillis(), 300_000, 1).firstOrNull()
                ?: return if (outbox.pendingCount(scope) > 0) Result.retry() else Result.success()
            val payload = try { outbox.decoded(event) } catch (_: Exception) {
                outbox.finish(event, OutboxState.REJECTED, JSONObject().put("message", "Data antrean tidak dapat dibuka; ajukan koreksi."))
                return@repeat
            }
            val action = when (event.operationType) {
                OutboxRepository.ATTENDANCE_CHECKIN -> "checkin"
                OutboxRepository.ATTENDANCE_CHECKOUT -> "checkout"
                else -> {
                    outbox.finish(event, OutboxState.REJECTED, JSONObject().put("message", "Operasi antrean tidak didukung."))
                    return@repeat
                }
            }
            val result = runtime.auth.authorized(scope) { session ->
                runtime.api.employeeRequest("POST", "/attendance/$action", payload, session.accessToken, session.deviceSessionId)
            }
            when (result) {
                is MobileResult.Success -> {
                    if (result.value.optString("status") == "accepted" && result.value.optString("client_event_id") == event.clientEventId) {
                        outbox.finish(event, OutboxState.SYNCED, result.value)
                    } else {
                        outbox.releaseForRetry(event, System.currentTimeMillis(), 30_000)
                        return Result.retry()
                    }
                }
                is MobileResult.Failure -> {
                    if (result.error.retryable || result.error.code == "SESSION_REQUIRED") {
                        outbox.releaseForRetry(event, System.currentTimeMillis(), OutboxBackoff.delayMs(event.attemptCount, event.clientEventId.hashCode()))
                        return Result.retry()
                    }
                    val terminal = when (result.error.code) {
                        "CAPTURE_EXPIRED" -> OutboxState.EXPIRED
                        "IDEMPOTENCY_CONFLICT" -> OutboxState.CONFLICT
                        else -> OutboxState.REJECTED
                    }
                    outbox.finish(event, terminal, JSONObject().put("message", result.error.message).put("code", result.error.code))
                }
            }
        }
        return if (outbox.pendingCount(scope) > 0) Result.retry() else Result.success()
    }

    companion object { const val ACCOUNT_SCOPE = "account_scope" }
}
