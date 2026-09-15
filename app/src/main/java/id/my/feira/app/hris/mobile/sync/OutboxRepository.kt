package id.my.feira.app.hris.mobile.sync

import android.content.Context
import androidx.room.Room
import java.util.UUID
import id.my.feira.app.hris.mobile.auth.KeystoreCipher
import org.json.JSONObject

/**
 * Account-bound durable queue. It stores transport intent only; no Attendance decision
 * or retry request is made until a future approved operation adapter is supplied.
 */
class OutboxRepository private constructor(private val database: OutboxDatabase) {
    private val dao = database.outboxDao()
    private val cipher = KeystoreCipher()

    fun recent(accountScope: String): List<OutboxEventEntity> = dao.recent(accountScope)
    fun pendingCount(accountScope: String): Int = dao.pendingCount(accountScope)
    fun decoded(event: OutboxEventEntity): JSONObject = JSONObject(cipher.decrypt(event.requestJson) ?: error("Data antrean tidak dapat dibuka."))
    fun recordResult(event: OutboxEventEntity, result: JSONObject) {
        // Terminal rows retain receipt/error only; GPS, QR and selfie are removed.
        dao.updatePayload(event.clientEventId, event.accountScope, cipher.encrypt(JSONObject().put("result", result).toString()))
    }
    fun finish(event: OutboxEventEntity, state: OutboxState, result: JSONObject) {
        database.runInTransaction {
            if (complete(event, state, System.currentTimeMillis())) recordResult(event, result)
        }
    }

    fun saveLocally(accountScope: String, operationType: String, requestJson: String, nowEpochMs: Long, clientEventId: String? = null): String {
        require(accountScope.startsWith("usr_")) { "A server-issued account scope is required." }
        require(operationType in ALLOWED_OPERATIONS) { "Unsupported operation type: $operationType" }
        require(requestJson.isNotBlank() && requestJson.length <= 3_000_000) { "Payload melebihi 2 MB lampiran." }
        val eventId = clientEventId ?: UUID.randomUUID().toString()
        database.runInTransaction {
        dao.insert(
            OutboxEventEntity(
                clientEventId = eventId,
                accountScope = accountScope,
                operationType = operationType,
                requestJson = cipher.encrypt(requestJson),
                state = OutboxState.LOCAL_SAVED,
                attemptCount = 0,
                nextAttemptAtEpochMs = nowEpochMs,
                leaseUntilEpochMs = null,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs,
            ),
        )
        check(dao.compareAndSetState(eventId, accountScope, OutboxState.LOCAL_SAVED, OutboxState.PENDING_SYNC, null, nowEpochMs) == 1)
        }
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
        dao.recoverExpiredLeases(accountScope, nowEpochMs) + dao.recoverLocal(accountScope)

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
