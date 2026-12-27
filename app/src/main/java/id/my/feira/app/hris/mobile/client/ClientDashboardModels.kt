package id.my.feira.app.hris.mobile.client

data class ClientSiteInfo(
    val id: Int,
    val name: String,
    val timezone: String,
    val latitude: Double?,
    val longitude: Double?,
    val radiusMeters: Int,
    val notes: String,
)

data class ClientDashboardPolicy(
    val editSite: Boolean = true,
    val tambahPegawai: Boolean = true,
    val editPolicy: Boolean = true,
    val izinKehadiran: Boolean = true,
    val izinOvertime: Boolean = false,
    val timesheetReview: Boolean = true,
    val reportKehadiran: Boolean = true,
    val multisiteRollup: Boolean = true,
    val rosterCoverage: Boolean = true,
    val attendanceForensics: Boolean = true,
    val commercialHub: Boolean = true,
    val executiveScorecard: Boolean = true,
    val patrolOps: Boolean = false,
    val guardTour: Boolean = false,
    val auditLog: Boolean = true,
    val manageClientUsers: Boolean = true,
    val payroll: Boolean = false,
)

data class ClientKpis(
    val totalEmployees: Int = 0,
    val presentToday: Int = 0,
    val lateToday: Int = 0,
    val absentToday: Int = 0,
    val leaveSakit: Int = 0,
    val leaveIzin: Int = 0,
    val leavePending: Int = 0,
    val overtimePending: Int = 0,
    val onTimeRate: Int = 0,
)

data class ClientAbsentEmployeeItem(
    val employee: String,
    val note: String,
)

data class ClientEmployeeItem(
    val id: Int,
    val name: String,
    val email: String,
    val employeeNumber: String,
    val noHp: String = "",
    val address: String = "",
    val gender: String = "",
    val statusNikah: String = "",
    val notes: String = "",
    val isActive: Boolean = true,
)

data class ClientAttendanceItem(
    val employee: String,
    val checkIn: String,
    val checkOut: String,
    val method: String,
    val riskLevel: String,
    val riskScore: Int = 0,
    val forensicSummary: String = "",
)

data class ClientAttendanceRangeItem(
    val employee: String,
    val date: String,
    val time: String,
    val action: String,
    val method: String,
    val riskLevel: String,
    val riskScore: Int = 0,
)

data class ClientUserItem(
    val id: Int,
    val name: String,
    val email: String,
    val role: String,
    val isActive: Boolean,
)

data class ClientContractInfo(
    val contractNo: String,
    val startDate: String,
    val endDate: String,
    val noticePeriodDays: Int = 30,
    val slaSummary: String,
)

data class ClientBillingSummaryInfo(
    val billingType: String = "",
    val unitCount: Int = 0,
    val calculatedAmount: Double = 0.0,
)

data class ClientSiteRollupItem(
    val id: Int,
    val name: String,
    val totalEmployees: Int = 0,
    val presentToday: Int = 0,
    val lateToday: Int = 0,
    val absentToday: Int = 0,
    val attendanceRate: Int = 0,
    val isCurrent: Boolean = false,
)

data class ClientRosterTodayItem(
    val id: Int,
    val employeeName: String,
    val employeeNip: String = "",
    val shiftName: String = "-",
    val startTime: String = "",
    val endTime: String = "",
    val workMode: String = "-",
    val status: String = "-",
)

data class ClientCoverageTodayItem(
    val id: Int,
    val absentName: String,
    val replacementName: String,
    val shiftName: String = "-",
    val reasonCode: String = "-",
    val status: String = "-",
)

data class ClientLeaveItem(
    val id: Int,
    val employeeName: String,
    val employeeNip: String = "",
    val leaveType: String = "-",
    val dateFrom: String = "-",
    val dateTo: String = "-",
    val reason: String = "-",
    val status: String = "-",
)

data class ClientOvertimeMonthSummary(
    val approvedMinutes: Int = 0,
    val pendingMinutes: Int = 0,
    val approvedCount: Int = 0,
    val pendingCount: Int = 0,
)

data class ClientAuditLogItem(
    val id: Int,
    val entityType: String = "-",
    val action: String = "-",
    val actorEmail: String = "-",
    val actorRole: String = "-",
    val summary: String = "-",
    val createdAt: String = "-",
)

data class ClientTimesheetItem(
    val id: Int,
    val employeeName: String,
    val employeeNip: String = "-",
    val periodStart: String,
    val periodEnd: String,
    val status: String,
    val lockedAt: String? = null,
    val presentDays: Int = 0,
    val netWorkMinutes: Int = 0,
    val canApprove: Boolean = false,
    val canReject: Boolean = false,
    val approvalRoutingActive: Boolean = false,
)

data class ClientCapabilityItem(
    val key: String,
    val label: String,
    val domain: String,
    val enabled: Boolean,
)

data class ClientPicInfo(
    val name: String = "",
    val title: String = "Client PIC",
    val email: String = "",
    val phone: String = "",
)

data class ClientDashboardState(
    val today: String = "",
    val tenantName: String = "PT. Group Mitra Indonesia",
    val mustChangePassword: Boolean = false,
    val clientTheme: String = "light",
    val clientPic: ClientPicInfo? = null,
    val clientName: String = "Client",
    val clientLegalName: String = "",
    val clientAddress: String = "",
    val site: ClientSiteInfo? = null,
    val availableSites: List<ClientSiteInfo> = emptyList(),
    val policy: ClientDashboardPolicy = ClientDashboardPolicy(),
    val canManageSite: Boolean = false,
    val canManagePolicies: Boolean = false,
    val canAddEmployees: Boolean = false,
    val canAddClientUsers: Boolean = true,
    val advancedReportingEnabled: Boolean = false,
    val kpis: ClientKpis = ClientKpis(),
    val absentEmployees: List<ClientAbsentEmployeeItem> = emptyList(),
    val employees: List<ClientEmployeeItem> = emptyList(),
    val attendanceRecords: List<ClientAttendanceItem> = emptyList(),
    val clientUsers: List<ClientUserItem> = emptyList(),
    val contract: ClientContractInfo? = null,
    val billingSummary: ClientBillingSummaryInfo? = null,
    val siteRollup: List<ClientSiteRollupItem> = emptyList(),
    val siteRosterToday: List<ClientRosterTodayItem> = emptyList(),
    val siteCoverageToday: List<ClientCoverageTodayItem> = emptyList(),
    val siteLeaves: List<ClientLeaveItem> = emptyList(),
    val overtimeMonthSummary: ClientOvertimeMonthSummary = ClientOvertimeMonthSummary(),
    val clientAuditLogs: List<ClientAuditLogItem> = emptyList(),
    val capabilities: List<ClientCapabilityItem> = emptyList(),
    val capabilityRevision: Int? = null,
)

data class ClientOvertimeSummary(
    val pendingCount: Int = 0,
    val approvedCount: Int = 0,
    val rejectedCount: Int = 0,
    val totalMinutes: Int = 0,
)

data class ClientOvertimeDutyOption(
    val id: Int,
    val label: String,
)

data class ClientOvertimeHistoryEntry(
    val action: String,
    val createdAt: String,
)

data class ClientOvertimeItem(
    val id: Int,
    val kind: String, // "authorization" | "request"
    val employeeName: String,
    val employeeEmail: String,
    val employeeNip: String = "-",
    val workDate: String,
    val authorizationType: String,
    val approvalTiming: String,
    val dutyMode: String?,
    val dutyModeLabel: String? = null,
    val dutyShiftName: String? = null,
    val generatedRosterId: Int? = null,
    val replacementEmployeeName: String? = null,
    val incidentReference: String? = null,
    val requestedMinutes: Int,
    val observedMinutes: Int,
    val approvedMinutes: Int?,
    val liveOvertimeMinutes: Int = 0,
    val liveOverCapMinutes: Int = 0,
    val liveStatus: String? = null,
    val policyMaxMinutes: Int? = null,
    val exceedsPolicyMax: Boolean = false,
    val dutyShortfallToleranceMinutes: Int = 90,
    val dutyMaximumMinutes: Int = 720,
    val policyVersion: String? = null,
    val slaHours: Int = 48,
    val isOverdue: Boolean = false,
    val isOvernight: Boolean = false,
    val timesheetId: Int? = null,
    val eligibleMinutes: Int? = null,
    val overtimePeriodStatus: String? = null,
    val approvalRoutingActive: Boolean = false,
    val status: String,
    val reason: String?,
    val rejectionReason: String?,
    val checkinTime: String?,
    val checkoutTime: String?,
    val scheduleStart: String?,
    val scheduleEnd: String?,
    val instructedByName: String?,
    val instructedByRole: String?,
    val instructionChannel: String?,
    val canApprove: Boolean,
    val canReject: Boolean,
    val history: List<ClientOvertimeHistoryEntry> = emptyList(),
    val dutyReplacementOptions: List<ClientOvertimeDutyOption> = emptyList(),
    val dutyShiftOptions: List<ClientOvertimeDutyOption> = emptyList(),
)

data class ClientOvertimeInbox(
    val summary: ClientOvertimeSummary = ClientOvertimeSummary(),
    val items: List<ClientOvertimeItem> = emptyList(),
)

data class ClientPatrolRouteOption(
    val id: Int,
    val name: String,
    val scanMode: String = "qr",
    val requireGps: Boolean = false,
    val requireSelfie: Boolean = false,
    val strictMode: Boolean = false,
    val roundsPerShift: Int = 1,
    val checkpointCount: Int = 0,
)

data class ClientPatrolCheckpoint(
    val id: Int,
    val name: String,
    val sequenceOrder: Int,
    val status: String,
    val scanMode: String = "qr",
    val markerValue: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Int? = null,
)

data class ClientPatrolMonitoringItem(
    val sessionId: Int,
    val employeeName: String,
    val status: String,
    val statusLabel: String,
    val completedCheckpoints: Int,
    val totalCheckpoints: Int,
    val startedAt: String = "",
)

data class ClientPatrolOpsEvent(
    val id: Int,
    val category: String,
    val severity: String,
    val status: String,
    val employeeName: String,
    val note: String,
    val createdAt: String,
    val eventType: String = "",
    val isEmergency: Boolean = false,
    val slaStatus: String = "",
    val direction: String = "",
    val vehiclePlate: String = "",
    val vehicleType: String = "",
    val gpsAccuracy: String = "",
    val acknowledgedAt: String = "",
    val resolvedAt: String = "",
    val responseMinutes: Double? = null,
    val resolutionMinutes: Double? = null,
    val supervisorNote: String = "",
)

data class ClientPatrolOverview(
    val guardTourEnabled: Boolean = false,
    val patrolOpsEnabled: Boolean = false,
    val routeId: Int? = null,
    val routeName: String? = null,
    val scanMode: String = "qr",
    val requireGps: Boolean = false,
    val requireSelfie: Boolean = false,
    val strictMode: Boolean = false,
    val roundsPerShift: Int = 1,
    val checkpointsCount: Int = 0,
    val checkpointLimit: Int = 0,
    val scansToday: Int = 0,
    val routes: List<ClientPatrolRouteOption> = emptyList(),
    val checkpoints: List<ClientPatrolCheckpoint> = emptyList(),
    val monitoringRows: List<ClientPatrolMonitoringItem> = emptyList(),
    val totalEvents: Int = 0,
    val openEvents: Int = 0,
    val criticalEvents: Int = 0,
    val lateSlaCount: Int = 0,
    val inProgressEvents: Int = 0,
    val resolvedEvents: Int = 0,
    val events: List<ClientPatrolOpsEvent> = emptyList(),
)

data class ClientPayrollPeriodItem(
    val id: Int,
    val periodStart: String,
    val periodEnd: String,
    val timesheetStatus: String,
    val overtimeStatus: String,
    val lockedAt: String?,
    val employeeCount: Int = 0,
    val approvedTimesheetCount: Int = 0,
    val approvedOvertimeMinutes: Int = 0,
    val pendingOvertimeCount: Int = 0,
    val payrollReady: Boolean = false,
)
