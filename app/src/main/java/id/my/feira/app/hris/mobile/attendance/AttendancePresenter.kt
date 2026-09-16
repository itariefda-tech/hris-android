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

    fun loadToday() {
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
            if (authRepository.cachedBootstrap()?.accountReference != account) return@launch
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
    ) {
        onStateChanged(currentContext, true, null, lastReceipt)
        scope.launch {
            val account = authRepository.cachedBootstrap()?.accountReference
            if (account.isNullOrBlank() || currentContext == null || contextAccount != account) {
                onStateChanged(currentContext, false, "Buka jadwal saat online sebelum menyimpan presensi.", lastReceipt)
                return@launch
            }
            if (action !in setOf("checkin", "checkout")) return@launch
            try {
                withContext(Dispatchers.IO) {
                    val outbox = id.my.feira.app.hris.mobile.sync.OutboxRepository.from(context)
                    if (outbox.recent(account).any { it.operationType == "attendance.$action" && it.state in setOf(
                        id.my.feira.app.hris.mobile.sync.OutboxState.PENDING_SYNC,
                        id.my.feira.app.hris.mobile.sync.OutboxState.RETRYING,
                        id.my.feira.app.hris.mobile.sync.OutboxState.SYNCING) }) {
                        error("Presensi ini masih menunggu sinkronisasi. Jangan kirim ulang.")
                    }
                    val eventId = UUID.randomUUID().toString()
                    val payload = org.json.JSONObject(AttendanceSubmitRequest(
                        clientEventId = eventId, method = method ?: if (selfieBase64 != null) "gps_selfie" else "gps",
                        lat = lat, lon = lon, accuracy = accuracy, selfieBase64 = selfieBase64, qrData = qrData,
                        deviceTimestamp = capturedAt ?: java.time.Instant.now().toString(),
                    ).asPayloadMap()).put("delivery_version", 1)
                        .put("site_id", currentContext?.site?.id)
                        .put("business_date", currentContext?.date)
                    outbox.saveLocally(account, "attendance.$action", payload.toString(), System.currentTimeMillis(), eventId)
                    id.my.feira.app.hris.mobile.sync.OutboxWorkScheduler(context).enqueue(account)
                }
                onStateChanged(currentContext, false, "Tersimpan di perangkat, menunggu bukti dari server. Lihat tab Antrean.", lastReceipt)
            } catch (failure: Exception) {
                onStateChanged(currentContext, false, failure.message ?: "Presensi belum tersimpan. Coba lagi.", lastReceipt)
            }
        }
    }

    fun close() {
        scope.cancel()
    }
}
