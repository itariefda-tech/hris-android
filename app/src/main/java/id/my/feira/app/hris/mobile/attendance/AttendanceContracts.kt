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

data class AttendanceBreakStatus(
    val enabled: Boolean = false,
    val breakOpen: Boolean = false,
    val breakStarted: Boolean = false,
    val breakEnded: Boolean = false,
    val breakType: String? = null,
    val name: String? = null,
    val minMinutes: Int? = null,
    val maxMinutes: Int? = null,
    val startTime: String? = null,
    val endTime: String? = null,
)

data class AttendanceOvertimePolicy(
    val allowPostCheckoutApproval: Boolean = false,
    val allowPostDutyApproval: Boolean = false,
    val allowEmergencyUnscheduledCheckin: Boolean = false,
    val dutyShortfallToleranceMinutes: Int = 0,
    val dutyMaximumMinutes: Int = 0,
    val emergencyCheckinAvailable: Boolean = false,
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
    val breakStatus: AttendanceBreakStatus = AttendanceBreakStatus(),
    val overtimePolicy: AttendanceOvertimePolicy = AttendanceOvertimePolicy(),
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
    val emergencyDuty: Boolean = false,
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
        if (emergencyDuty) {
            put("emergency_duty", true)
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

data class OvertimeAuthorizationItem(
    val id: Long,
    val workDate: String,
    val authorizationType: String,
    val approvalTiming: String,
    val dutyMode: String? = null,
    val requestedMinutes: Int = 0,
    val approvedMinutes: Int? = null,
    val observedMinutes: Int? = null,
    val status: String,
    val reason: String? = null,
    val rejectionReason: String? = null,
    val instructedByName: String? = null,
    val canCancel: Boolean = false,
    val createdAt: String? = null,
)

data class OvertimeCandidateItem(
    val workDate: String,
    val observedMinutes: Int = 0,
    val checkinAt: String? = null,
    val checkoutAt: String? = null,
    val scheduleStart: String? = null,
    val scheduleEnd: String? = null,
    val shiftName: String? = null,
    val daySourceLabel: String? = null,
    val eligible: Boolean = false,
    val exceedsPolicyMax: Boolean = false,
    val policyMaximumMinutes: Int = 0,
    val dutyShortfallToleranceMinutes: Int = 90,
    val dutyMaximumMinutes: Int = 720,
    val dutyBelowMinimumBehavior: String? = null,
    val blockers: List<String> = emptyList(),
)

data class OvertimeCandidatePolicy(
    val enabled: Boolean = false,
    val policyName: String? = null,
    val emptyReason: String? = null,
    val maxDays: Int = 0,
    val minimumEligibleMinutes: Int = 30,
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

/* ---------- Guard Tour & Patrol Ops (Fase 3) ---------------------------- */

data class GuardTourRoute(
    val id: Long,
    val name: String,
    val checkpointCount: Int = 0,
    val scanMode: String = "qr",
    val roundsPerShift: Int = 1,
    val roundIntervalMinutes: Int = 0,
    val slaWindowMinutes: Int = 0,
    val requireGps: Boolean = false,
    val requireSelfie: Boolean = false,
    val strictMode: Boolean = false,
)

data class GuardTourCheckpoint(
    val id: Long,
    val sequenceNo: Int,
    val name: String,
    val status: String = "pending",
    val radiusMeters: Int = 15,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val scannedAt: String? = null,
    val markerType: String = "qr",
    val markerValue: String = "",
    val markerReady: Boolean = false,
    val checklist: List<String> = emptyList(),
)

data class GuardTourScanItem(
    val checkpointSequence: Int,
    val checkpointName: String,
    val method: String,
    val validationStatus: String,
    val timestamp: String,
    val gpsDistanceM: Double? = null,
    val note: String? = null,
)

data class GuardTourHistoryItem(
    val id: Long,
    val date: String,
    val routeId: Long,
    val roundNo: Int,
    val status: String,
    val completedCheckpoints: Int,
    val totalCheckpoints: Int,
)

data class GuardTourSetupRequestItem(
    val id: Long,
    val status: String,
    val statusLabel: String,
    val actionLabel: String,
    val routeName: String,
    val checkpointName: String,
    val createdAt: String? = null,
    val reviewedNote: String? = null,
)

data class GuardTourStatusState(
    val status: String = "standby",
    val siteName: String = "",
    val businessDate: String = "",
    val checkinExists: Boolean = false,
    val checkoutExists: Boolean = false,
    val canStart: Boolean = false,
    val canScan: Boolean = false,
    val scanProofValue: String = "",
    val tourId: Long? = null,
    val tourStatus: String? = null,
    val tourStartedAt: String? = null,
    val tourDueAt: String? = null,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val percent: Int = 0,
    val currentRound: Int = 0,
    val nextRound: Int = 1,
    val targetRounds: Int = 1,
    val activeRoute: GuardTourRoute? = null,
    val routes: List<GuardTourRoute> = emptyList(),
    val checkpoints: List<GuardTourCheckpoint> = emptyList(),
    val recentScans: List<GuardTourScanItem> = emptyList(),
    val history: List<GuardTourHistoryItem> = emptyList(),
)

data class PatrolOpsSummary(
    val total: Int = 0,
    val open: Int = 0,
    val gate: Int = 0,
    val incident: Int = 0,
    val criticalOpen: Int = 0,
    val evidence: Int = 0,
)

data class PatrolOpsEventItem(
    val id: Long,
    val category: String,
    val eventType: String,
    val severity: String,
    val status: String,
    val siteName: String,
    val note: String,
    val createdAt: String,
    val isEmergency: Boolean = false,
    val hasPhoto: Boolean = false,
    val hasGps: Boolean = false,
)

/* ---------- Communication: Chat, Thread & Incident (Fase 4) ------------- */

data class CommChatRoom(
    val id: Long,
    val title: String,
    val roomType: String,
    val targetRole: String = "",
    val lastMessage: String = "",
    val lastMessageAt: String? = null,
    val unreadCount: Int = 0,
)

data class CommThreadItem(
    val id: Long,
    val title: String,
    val replyCount: Int = 0,
    val isLocked: Boolean = false,
)

data class CommChatMessage(
    val id: Long,
    val senderName: String,
    val message: String,
    val createdAt: String,
    val isOwn: Boolean = false,
    val canDelete: Boolean = false,
)

data class CommIncidentItem(
    val id: Long,
    val title: String,
    val description: String,
    val status: String = "open",
    val chatRoomId: Long? = null,
    val roomName: String? = null,
    val createdAt: String? = null,
)
