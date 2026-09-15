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
    private val authRepository: AuthRepository,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    private val onStateChanged: (today: AttendanceTodayContext?, loading: Boolean, error: String?, receipt: AttendanceReceipt?) -> Unit,
) {
    private var currentContext: AttendanceTodayContext? = null
    private var lastReceipt: AttendanceReceipt? = null

    fun loadToday() {
        onStateChanged(currentContext, true, null, lastReceipt)
        scope.launch {
            val session = authRepository.activeSession()
            if (session == null) {
                onStateChanged(null, false, "Sesi login tidak ditemukan.", null)
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                api.getAttendanceToday(session.accessToken, session.deviceSessionId)
            }
            when (result) {
                is MobileResult.Success -> {
                    currentContext = result.value
                    onStateChanged(result.value, false, null, lastReceipt)
                }
                is MobileResult.Failure -> {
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
    ) {
        onStateChanged(currentContext, true, null, lastReceipt)
        scope.launch {
            val session = authRepository.activeSession()
            if (session == null) {
                onStateChanged(currentContext, false, "Sesi login tidak ditemukan.", lastReceipt)
                return@launch
            }
            val resolvedMethod = when {
                method != null -> method
                selfieBase64 != null -> "gps_selfie"
                else -> "gps"
            }
            val request = AttendanceSubmitRequest(
                clientEventId = UUID.randomUUID().toString(),
                method = resolvedMethod,
                lat = lat,
                lon = lon,
                selfieBase64 = selfieBase64,
                qrData = qrData,
            )
            val result = withContext(Dispatchers.IO) {
                if (action.lowercase() == "checkin") {
                    api.attendanceCheckin(session.accessToken, session.deviceSessionId, request)
                } else {
                    api.attendanceCheckout(session.accessToken, session.deviceSessionId, request)
                }
            }
            when (result) {
                is MobileResult.Success -> {
                    lastReceipt = result.value
                    val todayRes = withContext(Dispatchers.IO) {
                        api.getAttendanceToday(session.accessToken, session.deviceSessionId)
                    }
                    if (todayRes is MobileResult.Success) {
                        currentContext = todayRes.value
                    }
                    onStateChanged(currentContext, false, null, lastReceipt)
                }
                is MobileResult.Failure -> {
                    onStateChanged(currentContext, false, result.error.message, lastReceipt)
                }
            }
        }
    }

    fun close() {
        scope.cancel()
    }
}
