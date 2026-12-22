package id.my.feira.app.hris.mobile.attendance

import id.my.feira.app.hris.mobile.auth.AuthRepository
import id.my.feira.app.hris.mobile.auth.MobileApi
import id.my.feira.app.hris.mobile.auth.MobileResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import id.my.feira.app.hris.mobile.sync.OutboxRepository
import id.my.feira.app.hris.mobile.sync.OutboxWorkScheduler
import java.util.UUID

class AttendancePresenter(
    private val api: MobileApi,
    private val context: android.content.Context,
    private val authRepository: AuthRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    private val onStateChanged: (today: AttendanceTodayContext?, loading: Boolean, error: String?, receipt: AttendanceReceipt?) -> Unit,
) {
    private var currentContext: AttendanceTodayContext? = null
    private var contextAccount: String? = null
    private var lastReceipt: AttendanceReceipt? = null
    private var submitting = false
    val submissionInProgress: Boolean get() = submitting

    fun loadToday() {
        if (submitting) return
        onStateChanged(currentContext, true, null, lastReceipt)
        scope.launch {
            val account = authRepository.cachedBootstrap()?.accountReference
            if (account.isNullOrBlank()) {
                onStateChanged(null, false, "Sesi login tidak ditemukan.", null)
                return@launch
            }
            if (contextAccount != account) { currentContext = null; lastReceipt = null; contextAccount = account }
            val result = withContext(Dispatchers.IO) {
                authRepository.authorized(account) { session -> api.getAttendanceToday(session.accessToken, session.deviceSessionId) }
            }
            if (authRepository.cachedBootstrap()?.accountReference != account || submitting) return@launch
            when (result) {
                is MobileResult.Success -> {
                    currentContext = result.value
                    withContext(Dispatchers.IO) {
                        id.my.feira.app.hris.mobile.auth.MobileRuntime.from(context).features.save(account, "attendance_today",
                            AttendanceTodayCodec.encode(result.value))
                    }
                    onStateChanged(result.value, false, null, lastReceipt)
                }
                is MobileResult.Failure -> {
                    if (currentContext == null) currentContext = withContext(Dispatchers.IO) {
                        id.my.feira.app.hris.mobile.auth.MobileRuntime.from(context).features.load(account, "attendance_today")?.let(AttendanceTodayCodec::decode)
                    }
                    onStateChanged(currentContext, false, result.error.message, lastReceipt)
                }
            }
        }
    }

    fun submit(
        action: String,
        lat: Double?,
        lon: Double?,
        selfieBase64: String?,
        method: String? = null,
        qrData: String? = null,
        accuracy: Float? = null,
        capturedAt: String? = null,
        clientVisitContext: String? = null,
        emergencyDuty: Boolean = false,
    ) {
        if (submitting || action !in setOf("checkin", "checkout")) return
        submitting = true
        lastReceipt = null
        onStateChanged(currentContext, true, null, null)
        scope.launch {
            val account = authRepository.cachedBootstrap()?.accountReference
            val today = currentContext
            if (account.isNullOrBlank() || today == null || contextAccount != account) {
                submitting = false
                onStateChanged(currentContext, false, "Buka jadwal saat online sebelum menyimpan presensi.", lastReceipt)
                return@launch
            }
            try {
                val eventId = UUID.randomUUID().toString()
                val resolvedMethod = method ?: if (selfieBase64 != null) "gps_selfie" else "gps"
                val deviceTimestamp = capturedAt ?: java.time.Instant.now().toString()
                val payload = org.json.JSONObject(AttendanceSubmitRequest(
                    clientEventId = eventId, method = resolvedMethod,
                    lat = lat, lon = lon, accuracy = accuracy, selfieBase64 = selfieBase64, qrData = qrData,
                    deviceTimestamp = deviceTimestamp,
                    clientVisitContext = clientVisitContext,
                    emergencyDuty = emergencyDuty && action == "checkin",
                ).asPayloadMap()).put("delivery_version", 1)
                    .put("site_id", today.site?.id)
                    .put("business_date", today.date)

                // ── Step 1: Try direct API call (like web) ──
                val directResult = withContext(Dispatchers.IO) {
                    authRepository.authorized(account) { session ->
                        api.employeeRequest("POST", "/attendance/$action", payload, session.accessToken, session.deviceSessionId)
                    }
                }
                if (authRepository.cachedBootstrap()?.accountReference != account) return@launch

                when (directResult) {
                    is MobileResult.Success -> {
                        // Direct success — identical to web behaviour
                        val data = directResult.value
                        if (data.optString("status") == "accepted" &&
                            data.optString("receipt_id").isNotBlank()) {
                            lastReceipt = AttendanceReceipt(
                                receiptId = data.optString("receipt_id"), clientEventId = data.optString("client_event_id"),
                                serverEventId = data.optLong("server_event_id").takeIf { it > 0 },
                                action = data.optString("action"), status = data.optString("status"),
                                occurredAt = data.optString("occurred_at"), date = data.optString("date"),
                                time = data.optString("time"), siteName = data.optString("site_name"),
                                message = data.optString("message", "Presensi diterima server."),
                            )
                            onStateChanged(currentContext, false, null, lastReceipt)
                            submitting = false
                            loadToday()
                        } else {
                            // Server returned success but unexpected format — save to outbox for retry
                            saveToOutboxAndSchedule(account, action, payload, eventId)
                            onStateChanged(currentContext, false,
                                "Bukti tersimpan lokal, menunggu konfirmasi server. Lihat Antrean.", null)
                        }
                    }
                    is MobileResult.Failure -> {
                        val error = directResult.error
                        if (error.retryable || error.code == "NETWORK_UNAVAILABLE" || error.code == "SESSION_REQUIRED") {
                            // ── Step 2: Network/transient error — save to outbox for retry ──
                            saveToOutboxAndSchedule(account, action, payload, eventId)
                            onStateChanged(currentContext, false,
                                "Koneksi bermasalah. Bukti tersimpan di perangkat; akan otomatis dikirim. Lihat Antrean.", null)
                        } else {
                            // ── Business rejection — show immediately, no queue (like web) ──
                            onStateChanged(currentContext, false, error.message, null)
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (authRepository.cachedBootstrap()?.accountReference == account) {
                    onStateChanged(currentContext, false, "Presensi belum tersimpan. Coba lagi.", null)
                }
            } finally {
                submitting = false
            }
        }
    }

    fun submitBreak(
        action: String,
        lat: Double?,
        lon: Double?,
        selfieBase64: String?,
        method: String? = null,
        qrData: String? = null,
        accuracy: Float? = null,
        capturedAt: String? = null,
    ) {
        val routePath = when (action) {
            "break_start", "break-start" -> "/attendance/break-start"
            "break_end", "break-end" -> "/attendance/break-end"
            else -> return
        }
        if (submitting) return
        submitting = true
        lastReceipt = null
        onStateChanged(currentContext, true, null, null)
        scope.launch {
            val account = authRepository.cachedBootstrap()?.accountReference
            val today = currentContext
            if (account.isNullOrBlank() || today == null || contextAccount != account) {
                submitting = false
                onStateChanged(currentContext, false, "Muat status hari ini sebelum mencatat break.", lastReceipt)
                return@launch
            }
            try {
                val eventId = UUID.randomUUID().toString()
                val resolvedMethod = method ?: if (selfieBase64 != null) "gps_selfie" else "gps"
                val deviceTimestamp = capturedAt ?: java.time.Instant.now().toString()
                val payload = org.json.JSONObject(AttendanceSubmitRequest(
                    clientEventId = eventId,
                    method = resolvedMethod,
                    lat = lat,
                    lon = lon,
                    accuracy = accuracy,
                    selfieBase64 = selfieBase64,
                    qrData = qrData,
                    deviceTimestamp = deviceTimestamp,
                ).asPayloadMap()).put("delivery_version", 1)
                    .put("site_id", today.site?.id)
                    .put("business_date", today.date)

                val result = withContext(Dispatchers.IO) {
                    authRepository.authorized(account) { session ->
                        api.employeeRequest("POST", routePath, payload, session.accessToken, session.deviceSessionId)
                    }
                }
                if (authRepository.cachedBootstrap()?.accountReference != account) return@launch

                when (result) {
                    is MobileResult.Success -> {
                        val data = result.value
                        val receipt = AttendanceReceipt(
                            receiptId = data.optString("receipt_id").ifBlank { "rcpt_${UUID.randomUUID().toString().take(12)}" },
                            clientEventId = data.optString("client_event_id", eventId),
                            serverEventId = data.optLong("server_event_id").takeIf { it > 0 },
                            action = data.optString("action", action),
                            status = data.optString("status", "accepted"),
                            occurredAt = data.optString("occurred_at"),
                            date = data.optString("date").takeIf { it.isNotBlank() },
                            time = data.optString("time").takeIf { it.isNotBlank() },
                            siteName = data.optString("site_name").takeIf { it.isNotBlank() },
                            message = data.optString("message", "Break berhasil dicatat."),
                        )
                        lastReceipt = receipt
                        onStateChanged(currentContext, false, null, receipt)
                        submitting = false
                        loadToday()
                    }
                    is MobileResult.Failure -> {
                        onStateChanged(currentContext, false, result.error.message, null)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (authRepository.cachedBootstrap()?.accountReference == account) {
                    onStateChanged(currentContext, false, "Break belum tersimpan. Coba lagi.", null)
                }
            } finally {
                submitting = false
            }
        }
    }

    private suspend fun saveToOutboxAndSchedule(account: String, action: String, payload: org.json.JSONObject, eventId: String) {
        withContext(Dispatchers.IO) {
            val outbox = OutboxRepository.from(context)
            outbox.saveLocally(account, "attendance.$action", payload.toString(), System.currentTimeMillis(), eventId)
            OutboxWorkScheduler(context).enqueue(account, initialDelaySeconds = 5)
        }
    }

    fun close() {
        scope.cancel()
    }
}
