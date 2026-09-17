package id.my.feira.app.hris.mobile.attendance

import org.json.JSONObject

enum class DutyStatus {
    OFF_DUTY,
    ON_DUTY,
    SHIFT_CLOSED,
}

data class AttendanceSite(
    val id: Long?,
    val name: String,
    val lat: Double?,
    val lng: Double?,
    val radiusMeters: Double,
)

data class AttendanceShift(
    val name: String,
    val startTime: String?,
    val endTime: String?,
)

data class AttendancePolicy(
    val allowGps: Boolean,
    val allowQr: Boolean,
    val requireSelfie: Boolean,
)

data class AttendanceTodayContext(
    val date: String,
    val dutyStatus: DutyStatus,
    val checkinTime: String?,
    val checkoutTime: String?,
    val site: AttendanceSite?,
    val shift: AttendanceShift?,
    val policy: AttendancePolicy,
    val ready: Boolean,
)

data class AttendanceSubmitRequest(
    val clientEventId: String,
    val method: String = "gps",
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracy: Float? = null,
    val selfieBase64: String? = null,
    val deviceTimestamp: String? = null,
    val qrData: String? = null,
) {
    fun asPayloadMap(): Map<String, Any> = buildMap {
        put("client_event_id", clientEventId)
        put("method", method)
        lat?.let { put("lat", it) }
        lon?.let { put("lon", it) }
        accuracy?.let { put("accuracy", it.toDouble()) }
        selfieBase64?.let { put("selfie_base64", it) }
        deviceTimestamp?.let { put("device_timestamp", it) }
        qrData?.takeIf { method == "qr" }?.let { put("qr_data", it) }
    }
}

data class AttendanceReceipt(
    val receiptId: String,
    val clientEventId: String,
    val serverEventId: Long?,
    val action: String,
    val status: String,
    val occurredAt: String,
    val date: String?,
    val time: String?,
    val siteName: String?,
    val message: String,
)

data class AttendanceScheduleItem(
    val date: String,
    val shiftName: String?,
    val startTime: String?,
    val endTime: String?,
    val siteName: String?,
    val isReady: Boolean,
    val isOffDay: Boolean,
    val workMode: String?,
)

