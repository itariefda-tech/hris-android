package id.my.feira.app.hris.mobile.sync

import android.content.Context
import androidx.room.Room
import java.util.UUID
import id.my.feira.app.hris.mobile.auth.KeystoreCipher
import org.json.JSONObject

/** Account-bound encrypted transport intents and server receipts. */
class OutboxRepository private constructor(private val database: OutboxDatabase) : OutboxDeliveryStore {
    private val dao = database.outboxDao()
    private val cipher = KeystoreCipher()

    fun recent(accountScope: String): List<OutboxEventEntity> = dao.recent(accountScope)
    override fun pendingCount(accountScope: String): Int = dao.pendingCount(accountScope)
    override fun find(account: String, eventId: String): OutboxEventEntity? = dao.find(account, eventId)
    override fun candidates(account: String, now: Long, manual: Boolean): List<OutboxEventEntity> = dao.candidates(account, now, manual)
    override fun decoded(event: OutboxEventEntity): JSONObject = JSONObject(cipher.decrypt(event.requestJson) ?: error("Data antrean tidak dapat dibuka."))
    private fun recordResult(event: OutboxEventEntity, result: JSONObject) {
        // Terminal rows retain receipt/error only; GPS, QR and selfie are removed.
        dao.updatePayload(event.clientEventId, event.accountScope, cipher.encrypt(JSONObject().put("result", result).toString()))
    }
    override fun finish(event: OutboxEventEntity, state: OutboxState, result: JSONObject): Boolean {
        var finished = false
        database.runInTransaction {
            require(state.isTerminal)
            finished = dao.completeTerminal(event.clientEventId, event.accountScope, state,
                System.currentTimeMillis(), event.leaseUntilEpochMs) == 1
            if (finished) recordResult(event, result)
        }
        return finished
    }

    fun saveLocally(accountScope: String, operationType: String, requestJson: String, nowEpochMs: Long, clientEventId: String? = null): String {
        require(accountScope.startsWith("usr_")) { "A server-issued account scope is required." }
        require(operationType in ALLOWED_OPERATIONS) { "Unsupported operation type: $operationType" }
        require(requestJson.isNotBlank() && requestJson.length <= 3_000_000) { "Payload melebihi 2 MB lampiran." }
        var eventId = clientEventId ?: UUID.randomUUID().toString()
        database.runInTransaction {
            // Repeated taps reuse the same durable intent. An old business day must not
            // block today's check-in, and history display limits must not affect deduplication.
            val date = JSONObject(requestJson).optString("business_date")
            val existing = dao.pendingOperation(accountScope, operationType).firstOrNull {
                date.isNotBlank() && runCatching { OutboxPayload.request(decoded(it)).optString("business_date") == date }.getOrDefault(false)
            }
            if (existing != null) {
                eventId = existing.clientEventId
                return@runInTransaction
            }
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

    override fun claim(event: OutboxEventEntity, now: Long): OutboxEventEntity? {
        val lease = now + 300_000L
        return if (dao.claim(event.accountScope, event.clientEventId, event.state, event.updatedAtEpochMs, now, lease) == 1)
            event.copy(state = OutboxState.SYNCING, leaseUntilEpochMs = lease, updatedAtEpochMs = now) else null
    }

    override fun retry(event: OutboxEventEntity, now: Long, delay: Long, error: JSONObject): Boolean {
        require(delay in 1_000..86_400_000) { "Retry delay must be bounded." }
        val encoded = cipher.encrypt(JSONObject().put("request", OutboxPayload.request(decoded(event)))
            .put("last_error", error).toString())
        var saved = false
        database.runInTransaction {
            saved = dao.scheduleRetry(event.clientEventId, event.accountScope, now + delay, now, event.leaseUntilEpochMs) == 1
            if (saved) dao.updatePayload(event.clientEventId, event.accountScope, encoded)
        }
        return saved
    }

    override fun recoverExpiredLeases(accountScope: String, nowEpochMs: Long): Int =
        dao.recoverExpiredLeases(accountScope, nowEpochMs) + dao.recoverLocal(accountScope)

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
