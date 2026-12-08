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
