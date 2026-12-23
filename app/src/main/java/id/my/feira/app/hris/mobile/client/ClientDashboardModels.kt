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
    val reportKehadiran: Boolean = true,
    val patrolOps: Boolean = false,
    val guardTour: Boolean = false,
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
)

data class ClientAttendanceRangeItem(
    val employee: String,
    val date: String,
    val time: String,
    val action: String,
    val method: String,
    val riskLevel: String,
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
    val slaSummary: String,
)

data class ClientCapabilityItem(
    val key: String,
    val label: String,
    val domain: String,
    val enabled: Boolean,
)

data class ClientDashboardState(
    val today: String = "",
    val tenantName: String = "PT. Group Mitra Indonesia",
    val mustChangePassword: Boolean = false,
    val clientName: String = "Client",
    val clientLegalName: String = "",
    val clientAddress: String = "",
    val site: ClientSiteInfo? = null,
    val availableSites: List<ClientSiteInfo> = emptyList(),
    val policy: ClientDashboardPolicy = ClientDashboardPolicy(),
    val canManageSite: Boolean = false,
    val canManagePolicies: Boolean = false,
    val canAddEmployees: Boolean = false,
    val kpis: ClientKpis = ClientKpis(),
    val absentEmployees: List<ClientAbsentEmployeeItem> = emptyList(),
    val employees: List<ClientEmployeeItem> = emptyList(),
    val attendanceRecords: List<ClientAttendanceItem> = emptyList(),
    val clientUsers: List<ClientUserItem> = emptyList(),
    val contract: ClientContractInfo? = null,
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

data class ClientPatrolCheckpoint(
    val id: Int,
    val name: String,
    val sequenceOrder: Int,
    val status: String,
)

data class ClientPatrolOpsEvent(
    val id: Int,
    val category: String,
    val severity: String,
    val status: String,
    val employeeName: String,
    val note: String,
    val createdAt: String,
)

data class ClientPatrolOverview(
    val guardTourEnabled: Boolean = false,
    val patrolOpsEnabled: Boolean = false,
    val routeName: String? = null,
    val checkpointsCount: Int = 0,
    val scansToday: Int = 0,
    val checkpoints: List<ClientPatrolCheckpoint> = emptyList(),
    val totalEvents: Int = 0,
    val openEvents: Int = 0,
    val criticalEvents: Int = 0,
    val events: List<ClientPatrolOpsEvent> = emptyList(),
)

data class ClientPayrollPeriodItem(
    val id: Int,
    val periodStart: String,
    val periodEnd: String,
    val timesheetStatus: String,
    val overtimeStatus: String,
    val lockedAt: String?,
)
