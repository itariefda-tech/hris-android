package id.my.feira.app.hris.mobile.sync

import id.my.feira.app.hris.mobile.auth.MobileApiError
import id.my.feira.app.hris.mobile.auth.MobileResult
import org.json.JSONObject

/** Storage operations are atomic and account-bound; delivery runs on an IO thread. */
interface OutboxDeliveryStore {
    fun find(account: String, eventId: String): OutboxEventEntity?
    fun candidates(account: String, now: Long, manual: Boolean): List<OutboxEventEntity>
    fun decoded(event: OutboxEventEntity): JSONObject
    fun claim(event: OutboxEventEntity, now: Long): OutboxEventEntity?
    fun retry(event: OutboxEventEntity, now: Long, delay: Long, error: JSONObject): Boolean
    fun finish(event: OutboxEventEntity, state: OutboxState, result: JSONObject): Boolean
    fun recoverExpiredLeases(accountScope: String, nowEpochMs: Long): Int
    fun pendingCount(accountScope: String): Int
}

/** Metadata stays encrypted locally and is never added to the immutable API payload. */
object OutboxPayload {
    fun request(stored: JSONObject): JSONObject = stored.optJSONObject("request") ?: stored
    fun message(stored: JSONObject): String {
        val detail = stored.optJSONObject("result") ?: stored.optJSONObject("last_error") ?: return ""
        val correlation = detail.optString("correlation_id").takeIf { it.isNotBlank() }
        return detail.optString("message") + (correlation?.let { " (Referensi: $it)" } ?: "")
    }

    fun canAttempt(event: OutboxEventEntity, stored: JSONObject, now: Long, manual: Boolean): Boolean {
        if (event.state !in setOf(OutboxState.PENDING_SYNC, OutboxState.RETRYING)) return false
        if (event.nextAttemptAtEpochMs <= now) return true
        // Explicit user retries can bypass transport backoff, never a server busy/rate-limit delay.
        val code = stored.optJSONObject("last_error")?.optString("code").orEmpty()
        // Older app versions did not retain error details. Permit one manual
        // attempt, then the newly recorded server response controls future retries.
        return manual && code in setOf("", "NETWORK_UNAVAILABLE", "SESSION_REQUIRED")
    }
}

data class OutboxDeliveryResult(val state: OutboxState?, val detail: JSONObject? = null)

/** One delivery path for the submit button, manual sync, and durable background recovery. */
class OutboxDelivery(
    private val store: OutboxDeliveryStore,
    private val isCurrentAccount: (String) -> Boolean,
    private val send: (String, String, JSONObject) -> MobileResult<JSONObject>,
    private val now: () -> Long = System::currentTimeMillis,
) {
    fun deliver(account: String, eventId: String, manual: Boolean = false): OutboxDeliveryResult {
        if (!isCurrentAccount(account)) return OutboxDeliveryResult(null)
        val candidate = store.find(account, eventId) ?: return OutboxDeliveryResult(null)
        val stored = runCatching { store.decoded(candidate) }.getOrNull()
        if (candidate.state.isTerminal) return OutboxDeliveryResult(candidate.state, stored?.optJSONObject("result"))
        if (!OutboxPayload.canAttempt(candidate, stored ?: JSONObject(), now(), manual)) {
            return OutboxDeliveryResult(candidate.state, stored?.optJSONObject("last_error"))
        }
        val event = store.claim(candidate, now()) ?: return OutboxDeliveryResult(OutboxState.SYNCING)
        if (stored == null) return finish(event, OutboxState.REJECTED,
            errorDetail("LOCAL_DATA_UNREADABLE", "Data antrean tidak dapat dibuka; ajukan koreksi."))
        val action = when (event.operationType) {
            OutboxRepository.ATTENDANCE_CHECKIN -> "checkin"
            OutboxRepository.ATTENDANCE_CHECKOUT -> "checkout"
            else -> return finish(event, OutboxState.REJECTED,
                errorDetail("UNSUPPORTED_OPERATION", "Operasi antrean tidak didukung."))
        }
        val payload = OutboxPayload.request(stored)
        // Refresh device_timestamp on retry so the server does not reject the
        // event as CAPTURE_EXPIRED.  The idempotency digest on the server
        // excludes volatile fields, so the refreshed timestamp is safe.
        if (payload.has("delivery_version")) {
            payload.put("device_timestamp", java.time.Instant.ofEpochMilli(now()).toString())
        }
        val response = send(account, action, payload)
        return when (response) {
            is MobileResult.Success -> {
                val receipt = response.value
                if (receipt.optString("status") == "accepted" &&
                    receipt.optString("client_event_id") == event.clientEventId &&
                    receipt.optString("action") == action && receipt.optString("receipt_id").isNotBlank()) {
                    finish(event, OutboxState.SYNCED, receipt)
                } else retry(event, MobileApiError("INVALID_RECEIPT",
                    "Bukti server belum sesuai transaksi. Presensi belum dapat dikonfirmasi.", true))
            }
            is MobileResult.Failure -> {
                val error = response.error
                if (error.retryable || error.code == "SESSION_REQUIRED") retry(event, error)
                else finish(event, when (error.code) {
                    "CAPTURE_EXPIRED" -> OutboxState.EXPIRED
                    "IDEMPOTENCY_CONFLICT" -> OutboxState.CONFLICT
                    else -> OutboxState.REJECTED
                }, errorDetail(error))
            }
        }
    }

    fun drain(account: String, manual: Boolean = false): Boolean {
        if (!isCurrentAccount(account)) return false
        store.recoverExpiredLeases(account, now())
        // Snapshot IDs once: each transaction gets at most one attempt per invocation.
        // A deferred/retrying row must not prevent later due rows from being delivered.
        store.candidates(account, now(), manual).forEach { deliver(account, it.clientEventId, manual) }
        return isCurrentAccount(account) && store.pendingCount(account) > 0
    }

    private fun retry(event: OutboxEventEntity, error: MobileApiError): OutboxDeliveryResult {
        val detail = errorDetail(error)
        val saved = store.retry(event, now(), OutboxBackoff.delayMs(event.attemptCount, event.clientEventId.hashCode()), detail)
        return OutboxDeliveryResult(if (saved) OutboxState.RETRYING else OutboxState.SYNCING, detail)
    }

    private fun finish(event: OutboxEventEntity, state: OutboxState, detail: JSONObject): OutboxDeliveryResult =
        OutboxDeliveryResult(if (store.finish(event, state, detail)) state else OutboxState.SYNCING, detail)

    private fun errorDetail(error: MobileApiError): JSONObject = errorDetail(error.code, error.message).apply {
        error.extra?.optString("correlation_id")?.takeIf { it.isNotBlank() }?.let { put("correlation_id", it) }
    }

    private fun errorDetail(code: String, message: String) = JSONObject().put("code", code).put("message", message)
}
