package id.my.feira.app.hris.mobile.attendance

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
    val lat: Double?,
    val lon: Double?,
    val accuracy: Float? = null,
    val selfieBase64: String? = null,
    val deviceTimestamp: String? = null,
)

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
