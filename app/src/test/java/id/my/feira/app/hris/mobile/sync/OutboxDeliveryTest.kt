package id.my.feira.app.hris.mobile.sync

import id.my.feira.app.hris.mobile.auth.HttpMobileApi
import id.my.feira.app.hris.mobile.auth.MobileApiError
import id.my.feira.app.hris.mobile.auth.MobileResult
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class OutboxDeliveryTest {
    private val account = "usr_synthetic"
    private var clock = 1_000_000L
    private val store = MemoryStore()

    @Test fun onlineSubmitImmediatelyReturnsMatchingReceiptAndRemovesEvidence() {
        val event = save("first")
        var calls = 0
        val delivery = delivery { _, _, payload -> calls++; accepted(payload) }
        val result = delivery.deliver(account, event.clientEventId)
        assertEquals(OutboxState.SYNCED, result.state)
        assertEquals("first", result.detail!!.getString("client_event_id"))
        assertEquals(1, calls)
        assertFalse(store.decoded(store.find(account, "first")!!).has("lat"))
        delivery.deliver(account, "first", manual = true)
        assertEquals("Terminal events must not be posted again", 1, calls)
    }

    @Test fun lostResponseIsRetriedWithExactlyTheSamePayloadAndEventId() {
        save("lost-response")
        val sent = mutableListOf<String>()
        val delivery = delivery { _, _, payload ->
            sent += payload.toString()
            if (sent.size == 1) failure("NETWORK_UNAVAILABLE", true) else accepted(payload)
        }
        assertEquals(OutboxState.RETRYING, delivery.deliver(account, "lost-response").state)
        val stored = store.decoded(store.find(account, "lost-response")!!)
        assertEquals("NETWORK_UNAVAILABLE", stored.getJSONObject("last_error").getString("code"))
        clock += 1_000L
        assertEquals(OutboxState.SYNCED, delivery.deliver(account, "lost-response", manual = true).state)
        // Business identity fields must be preserved across retries; only the
        // volatile device_timestamp is refreshed to prevent CAPTURE_EXPIRED.
        val first = JSONObject(sent[0])
        val second = JSONObject(sent[1])
        assertEquals(first.getString("client_event_id"), second.getString("client_event_id"))
        assertEquals(first.getDouble("lat"), second.getDouble("lat"), 0.0)
        assertEquals(first.getDouble("lon"), second.getDouble("lon"), 0.0)
        assertEquals(first.getInt("delivery_version"), second.getInt("delivery_version"))
        assertNotEquals("device_timestamp must be refreshed on retry", sent[0], sent[1])
        assertFalse(JSONObject(sent[1]).has("last_error"))
    }

    @Test fun manualSyncBypassesTransportDelayButBackgroundHonorsIt() {
        save("retry")
        var calls = 0
        val delivery = delivery { _, _, payload ->
            calls++
            if (calls == 1) failure("NETWORK_UNAVAILABLE", true) else accepted(payload)
        }
        delivery.deliver(account, "retry")
        assertTrue(delivery.drain(account))
        assertEquals(1, calls)
        assertFalse(delivery.drain(account, manual = true))
        assertEquals(2, calls)
    }

    @Test fun manualSyncDoesNotHammerServerBusyOrRateLimitedRequests() {
        for (code in listOf("OPERATION_PROCESSING", "RATE_LIMITED")) {
            save(code)
            var calls = 0
            val delivery = delivery { _, _, _ -> calls++; failure(code, true) }
            delivery.deliver(account, code)
            repeat(10) { delivery.deliver(account, code, manual = true) }
            assertEquals(1, calls)
        }
    }

    @Test fun manualSyncCanRecoverLegacyQueueWithoutDiagnosticMetadata() {
        val event = save("legacy").copy(state = OutboxState.RETRYING, nextAttemptAtEpochMs = clock + 21_600_000)
        store.rows[event.clientEventId] = event
        val delivery = delivery { _, _, payload -> accepted(payload) }
        assertEquals(OutboxState.RETRYING, delivery.deliver(account, "legacy").state)
        assertEquals(OutboxState.SYNCED, delivery.deliver(account, "legacy", manual = true).state)
    }

    @Test fun sessionRequiredRemainsPendingWithActionableMessage() {
        save("session")
        val result = delivery { _, _, _ -> MobileResult.Failure(
            MobileApiError("SESSION_REQUIRED", "Silakan login kembali.", false))
        }.deliver(account, "session")
        assertEquals(OutboxState.RETRYING, result.state)
        assertEquals("Silakan login kembali.", result.detail!!.getString("message"))
        assertTrue(store.decoded(store.find(account, "session")!!).has("request"))
    }

    @Test fun failingOlderEventDoesNotBlockNewDueEvent() {
        save("old")
        save("new")
        val delivery = delivery { _, _, payload ->
            if (payload.getString("client_event_id") == "old") failure("OPERATION_PROCESSING", true)
            else accepted(payload)
        }
        assertTrue(delivery.drain(account))
        assertEquals(OutboxState.RETRYING, store.find(account, "old")!!.state)
        assertEquals(OutboxState.SYNCED, store.find(account, "new")!!.state)
    }

    @Test fun webCheckinDoesNotFalselyConfirmTheAndroidTransaction() {
        save("web-exists")
        val result = delivery { _, _, _ -> failure("ALREADY_CHECKED_IN", false) }
            .deliver(account, "web-exists")
        assertEquals(OutboxState.REJECTED, result.state)
        assertFalse(result.state!!.isPending)
        assertEquals("ALREADY_CHECKED_IN", result.detail!!.getString("code"))
    }

    @Test fun expiredEvidenceIsTerminalAndNeverResent() {
        save("expired")
        var calls = 0
        val delivery = delivery { _, _, _ -> calls++; failure("CAPTURE_EXPIRED", false) }
        assertEquals(OutboxState.EXPIRED, delivery.deliver(account, "expired").state)
        assertFalse(delivery.drain(account, manual = true))
        assertEquals(1, calls)
    }

    @Test fun mismatchedOrIncompleteReceiptCannotBecomeSuccess() {
        for (field in listOf("client_event_id", "action", "receipt_id", "status")) {
            save(field)
            val delivery = delivery { _, _, payload ->
                val receipt = (accepted(payload) as MobileResult.Success).value
                receipt.remove(field)
                MobileResult.Success(receipt)
            }
            val result = delivery.deliver(account, field)
            assertEquals(OutboxState.RETRYING, result.state)
            assertEquals("INVALID_RECEIPT", result.detail!!.getString("code"))
        }
    }

    @Test fun anotherAccountCannotClaimOrSendEvidence() {
        save("private")
        val delivery = delivery { _, _, _ -> error("must not send") }
        assertNull(delivery.deliver("usr_other", "private").state)
        assertFalse(delivery.drain("usr_other", manual = true))
        assertEquals(OutboxState.PENDING_SYNC, store.find(account, "private")!!.state)
    }

    @Test fun simultaneousForegroundAndWorkerDoNotDoubleSend() {
        save("concurrent")
        val started = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val delivery = delivery { _, _, payload ->
            started.countDown()
            check(finish.await(5, TimeUnit.SECONDS))
            accepted(payload)
        }
        val pool = Executors.newSingleThreadExecutor()
        try {
            val request = pool.submit<OutboxDeliveryResult> { delivery.deliver(account, "concurrent") }
            assertTrue(started.await(5, TimeUnit.SECONDS))
            assertEquals(OutboxState.SYNCING, delivery.deliver(account, "concurrent", manual = true).state)
            finish.countDown()
            assertEquals(OutboxState.SYNCED, request.get(5, TimeUnit.SECONDS).state)
        } finally {
            finish.countDown()
            pool.shutdownNow()
        }
    }

    @Test fun serverDiagnosticReferenceSurvivesRetry() {
        save("diagnostic")
        val result = delivery { _, _, _ -> MobileResult.Failure(MobileApiError(
            "OPERATION_PROCESSING", "Masih diproses", true, JSONObject().put("correlation_id", "synthetic-ref")))
        }.deliver(account, "diagnostic")
        assertEquals(OutboxState.RETRYING, result.state)
        assertTrue(OutboxPayload.message(store.decoded(store.find(account, "diagnostic")!!)).contains("synthetic-ref"))
    }

    @Test fun realHttpEnvelopeGoesThroughSharedDeliveryAndIsNotLeftQueued() {
        save("http")
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/mobile/attendance/checkin") { exchange ->
            val payload = JSONObject(exchange.requestBody.bufferedReader().use { it.readText() })
            val receipt = (accepted(payload) as MobileResult.Success).value
            val response = JSONObject().put("ok", true).put("data", receipt).toString().toByteArray()
            exchange.sendResponseHeaders(201, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        try {
            val api = HttpMobileApi("http://127.0.0.1:${server.address.port}")
            val delivery = delivery { _, action, payload ->
                api.employeeRequest("POST", "/attendance/$action", payload, "ma_synthetic", "ms_synthetic")
            }
            assertEquals(OutboxState.SYNCED, delivery.deliver(account, "http").state)
        } finally { server.stop(0) }
    }

    private fun save(id: String): OutboxEventEntity = OutboxEventEntity(id, account, "attendance.checkin",
        JSONObject().put("client_event_id", id).put("lat", -6.0).put("lon", 106.0)
            .put("device_timestamp", "2026-09-23T01:00:00Z").put("delivery_version", 1).toString(),
        OutboxState.PENDING_SYNC, 0, clock, null, clock, clock).also { store.rows[id] = it }

    private fun delivery(send: (String, String, JSONObject) -> MobileResult<JSONObject>) =
        OutboxDelivery(store, { it == account }, send, { clock })

    private fun failure(code: String, retryable: Boolean) = MobileResult.Failure(MobileApiError(code, code, retryable))
    private fun accepted(payload: JSONObject): MobileResult<JSONObject> = MobileResult.Success(JSONObject()
        .put("status", "accepted").put("client_event_id", payload.getString("client_event_id"))
        .put("action", "checkin").put("receipt_id", "rcpt_synthetic"))

    private class MemoryStore : OutboxDeliveryStore {
        val rows = linkedMapOf<String, OutboxEventEntity>()
        @Synchronized override fun find(account: String, eventId: String) = rows[eventId]?.takeIf { it.accountScope == account }
        @Synchronized override fun candidates(account: String, now: Long, manual: Boolean) = rows.values.filter {
            it.accountScope == account && it.state in setOf(OutboxState.PENDING_SYNC, OutboxState.RETRYING) &&
                (manual || it.nextAttemptAtEpochMs <= now)
        }.toList()
        override fun decoded(event: OutboxEventEntity) = JSONObject(event.requestJson)
        @Synchronized override fun claim(event: OutboxEventEntity, now: Long): OutboxEventEntity? {
            if (rows[event.clientEventId] != event) return null
            return event.copy(state = OutboxState.SYNCING, leaseUntilEpochMs = now + 300_000, updatedAtEpochMs = now)
                .also { rows[event.clientEventId] = it }
        }
        @Synchronized override fun retry(event: OutboxEventEntity, now: Long, delay: Long, error: JSONObject): Boolean {
            if (rows[event.clientEventId] != event) return false
            rows[event.clientEventId] = event.copy(state = OutboxState.RETRYING, attemptCount = event.attemptCount + 1,
                nextAttemptAtEpochMs = now + delay, leaseUntilEpochMs = null, updatedAtEpochMs = now,
                requestJson = JSONObject().put("request", OutboxPayload.request(decoded(event))).put("last_error", error).toString())
            return true
        }
        @Synchronized override fun finish(event: OutboxEventEntity, state: OutboxState, result: JSONObject): Boolean {
            if (rows[event.clientEventId] != event) return false
            rows[event.clientEventId] = event.copy(state = state, leaseUntilEpochMs = null,
                requestJson = JSONObject().put("result", result).toString())
            return true
        }
        override fun recoverExpiredLeases(accountScope: String, nowEpochMs: Long) = 0
        @Synchronized override fun pendingCount(accountScope: String) = rows.values.count { it.accountScope == accountScope && it.state.isPending }
    }
}
