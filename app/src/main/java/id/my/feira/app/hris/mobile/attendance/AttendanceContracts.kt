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
    val workMode: String? = null,
    val workModeLabel: String? = null,
    val requiresSiteGeofence: Boolean = true,
    val jobTitle: String = "",
) {
    val isVisitMode: Boolean
        get() = workMode?.uppercase() in setOf("CLIENT_VISIT", "VISIT")
}

data class AttendanceSubmitRequest(
    val clientEventId: String,
    val method: String = "gps",
    val lat: Double? = null,
    val lon: Double? = null,
    val accuracy: Float? = null,
    val selfieBase64: String? = null,
    val deviceTimestamp: String? = null,
    val qrData: String? = null,
    val clientVisitContext: String? = null,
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
        clientVisitContext?.takeIf { it.isNotBlank() }?.let {
            put("client_visit_context", it)
            put("notes", it)
        }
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

data class AttendanceLeaveItem(
    val id: Long,
    val leaveType: String,
    val requestKind: String?,
    val dateFrom: String,
    val dateTo: String,
    val reason: String?,
    val status: String,
    val createdAt: String?,
)

data class AttendanceRegularizationItem(
    val id: Long,
    val workDate: String,
    val correctionType: String,
    val reason: String?,
    val status: String,
    val createdAt: String?,
    val regularizationType: String? = null,
    val time: String? = null,
)

data class AttendanceDayItem(
    val date: String,
    val dayName: String = "",
    val status: String,
    val statusLabel: String,
    val checkin: String? = null,
    val checkout: String? = null,
)

data class AttendanceMonthlySummary(
    val present: Int,
    val late: Int,
    val izin: Int,
    val sakit: Int,
    val leave: Int,
    val absent: Int,
    val workingDays: Int,
    val period: String?,
    val days: List<AttendanceDayItem> = emptyList(),
)

data class AttendanceDailyRecord(
    val date: String,
    val status: String,
    val checkinTime: String?,
    val checkoutTime: String?,
    val shiftName: String?,
    val shiftStart: String?,
    val shiftEnd: String?,
    val siteName: String?,
    val isOffDay: Boolean,
    val leaveType: String?,
    val leaveReason: String?,
    val method: String?,
)

data class AttendanceNotificationItem(
    val id: Long,
    val title: String,
    val message: String,
    val type: String,
    val isRead: Boolean,
    val createdAt: String,
)

data class AttendanceAnnouncementItem(
    val id: Long,
    val title: String,
    val message: String,
    val targetType: String,
    val isMandatory: Boolean,
    val isRead: Boolean,
    val createdAt: String,
    val readAt: String?,
)

data class PersonalArchiveItem(
    val key: String,
    val label: String,
    val status: String
)

data class PersonalArchivePayload(
    val name: String,
    val email: String,
    val site: String,
    val client: String,
    val jobTitle: String,
    val post: String,
    val shift: String,
    val dutyStatus: String,
    val nik: String,
    val phone: String,
    val address: String,
    val gender: String,
    val maritalStatus: String,
    val notes: String,
    val archiveVerified: Int,
    val archivePending: Int,
    val archiveTotal: Int,
    val items: List<PersonalArchiveItem>,
    val employeeNumber: String = "-",
    val birthPlace: String = "-",
    val birthDate: String = "-",
    val religion: String = "-",
    val bloodType: String = "-",
    val nationality: String = "-",
    val ktpNumber: String = "-",
    val npwpNumber: String = "-",
    val firstJoinDate: String = "-",
    val province: String = "-",
    val city: String = "-",
    val district: String = "-",
    val village: String = "-",
    val postalCode: String = "-",
    val numberOfDependents: String = "-",
    val emergencyContact: String = "-",
)

/* ---------- Payslip / Slip Gaji ----------------------------------------- */

data class PayslipAmounts(
    val baseSalary: Double,
    val grossSalary: Double,
    val allowances: Double,
    val deductions: Double,
    val netSalary: Double
)

data class PayslipAttendance(
    val workingDays: Int,
    val attendanceDays: Int,
    val leaveDays: Int,
    val lateDays: Int,
    val absentDays: Int
)

data class PayslipItem(
    val reference: String,
    val period: String,
    val status: String,
    val publishedAt: String?,
    val payDate: String?,
    val currency: String,
    val amounts: PayslipAmounts,
    val attendance: PayslipAttendance,
    val allowanceComponents: Map<String, Double>,
    val deductionComponents: Map<String, Double>
)

data class PayslipListPayload(
    val items: List<PayslipItem>,
    val nextCursor: String?,
    val privacy: String?
)


/* ---------- Logistics & Registration Fee --------------------------------- */

data class LogisticsItem(
    val id: Long = 0,
    val category: String = "",
    val itemCode: String = "",
    val itemName: String = "",
    val size: String = "",
    val quantity: Int = 0,
    val receivedStatus: String = "SHORTAGE",
    val notes: String = "",
) {
    val isReceived: Boolean get() = receivedStatus.uppercase() == "RECEIVED"
    val hasQuota: Boolean get() = quantity > 0
    val isShortage: Boolean get() = quantity > 0 && !isReceived
}

data class RegistrationFeeInfo(
    val totalFee: Double = 0.0,
    val downPayment: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val monthlyInstallment: Double = 0.0,
    val installmentCount: Int = 0,
    val deductionStartPeriod: String = "",
    val paymentDate: String = "",
    val dutyStartDate: String = "",
    val cashierName: String = "",
    val receiverName: String = "",
    val hrdOfficerName: String = "",
    val status: String = "ACTIVE",
    val payrollComponentId: Long? = null,
)

data class RecruitmentAdminDoc(
    val docCode: String = "",
    val docName: String = "",
    val isChecked: Boolean = false,
    val notes: String = "",
)

data class LogisticsReport(
    val id: Long = 0,
    val candidateName: String = "",
    val projectName: String = "",
    val positionName: String = "",
    val formDate: String = "",
    val completenessStatus: String = "KURANG",
    val operationalInductionPassed: Boolean = false,
    val inductionDate: String = "",
    val notes: String = "",
    val shortageItems: List<String> = emptyList(),
    val registrationFee: RegistrationFeeInfo = RegistrationFeeInfo(),
    val items: List<LogisticsItem> = emptyList(),
    val adminDocs: List<RecruitmentAdminDoc> = emptyList(),
) {
    val isComplete: Boolean get() = completenessStatus.uppercase() == "LENGKAP"
    val totalQuotaItems: Int get() = items.count { it.hasQuota }
    val receivedCount: Int get() = items.count { it.hasQuota && it.isReceived }
    val shortageCount: Int get() = items.count { it.isShortage }
}
