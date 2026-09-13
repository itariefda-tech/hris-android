package id.my.feira.app.hris.mobile.sync

import android.content.Context
import androidx.room.Room
import java.util.UUID

/**
 * Account-bound durable queue. It stores transport intent only; no Attendance decision
 * or retry request is made until a future approved operation adapter is supplied.
 */
class OutboxRepository private constructor(private val database: OutboxDatabase) {
    private val dao = database.outboxDao()

    fun saveLocally(accountScope: String, operationType: String, requestJson: String, nowEpochMs: Long, clientEventId: String? = null): String {
        require(accountScope.startsWith("usr_")) { "A server-issued account scope is required." }
        require(operationType in ALLOWED_OPERATIONS) { "Unsupported operation type: $operationType" }
        require(requestJson.isNotBlank() && requestJson.length <= 65_536) { "Invalid request payload." }
        val eventId = clientEventId ?: UUID.randomUUID().toString()
        dao.insert(
            OutboxEventEntity(
                clientEventId = eventId,
                accountScope = accountScope,
                operationType = operationType,
                requestJson = requestJson,
                state = OutboxState.LOCAL_SAVED,
                attemptCount = 0,
                nextAttemptAtEpochMs = nowEpochMs,
                leaseUntilEpochMs = null,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs,
            ),
        )
        check(dao.compareAndSetState(eventId, accountScope, OutboxState.LOCAL_SAVED, OutboxState.PENDING_SYNC, null, nowEpochMs) == 1)
        return eventId
    }

    fun claimDue(accountScope: String, nowEpochMs: Long, leaseDurationMs: Long, limit: Int = 10): List<OutboxEventEntity> {
        require(leaseDurationMs in 1_000..300_000) { "Lease must be bounded." }
        return dao.due(accountScope, nowEpochMs, limit.coerceIn(1, 20)).mapNotNull { event ->
            if (dao.compareAndSetState(event.clientEventId, accountScope, event.state, OutboxState.SYNCING, nowEpochMs + leaseDurationMs, nowEpochMs) == 1) event else null
        }
    }

    fun releaseForRetry(event: OutboxEventEntity, nowEpochMs: Long, delayMs: Long): Boolean {
        require(delayMs in 1_000..86_400_000) { "Retry delay must be bounded." }
        return dao.scheduleRetry(event.clientEventId, event.accountScope, nowEpochMs + delayMs, nowEpochMs) == 1
    }

    fun recoverExpiredLeases(accountScope: String, nowEpochMs: Long): Int =
        dao.recoverExpiredLeases(accountScope, nowEpochMs)

    fun complete(event: OutboxEventEntity, terminalState: OutboxState, nowEpochMs: Long): Boolean {
        require(terminalState in setOf(OutboxState.SYNCED, OutboxState.REJECTED, OutboxState.CONFLICT, OutboxState.EXPIRED))
        return dao.completeTerminal(event.clientEventId, event.accountScope, terminalState, nowEpochMs) == 1
    }

    companion object {
        const val SYNTHETIC_OPERATION = "synthetic.echo"
        const val ATTENDANCE_CHECKIN = "attendance.checkin"
        const val ATTENDANCE_CHECKOUT = "attendance.checkout"
        val ALLOWED_OPERATIONS = setOf(SYNTHETIC_OPERATION, ATTENDANCE_CHECKIN, ATTENDANCE_CHECKOUT)
        @Volatile private var instance: OutboxRepository? = null

        fun from(context: Context): OutboxRepository = instance ?: synchronized(this) {
            instance ?: OutboxRepository(
                Room.databaseBuilder(context.applicationContext, OutboxDatabase::class.java, "hris-mobile-outbox.db")
                    .build(),
            ).also { instance = it }
        }
    }
}
