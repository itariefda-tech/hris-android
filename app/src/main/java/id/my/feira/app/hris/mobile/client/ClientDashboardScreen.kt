package id.my.feira.app.hris.mobile.client

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.feira.app.hris.mobile.R
import id.my.feira.app.hris.mobile.attendance.AttendanceGlyph
import id.my.feira.app.hris.mobile.attendance.AttendanceIcon
import id.my.feira.app.hris.mobile.auth.BootstrapSnapshot
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import id.my.feira.app.hris.mobile.ui.EmployeeV2Palette
import id.my.feira.app.hris.mobile.ui.HrisEmployeeV2Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object ClientThemeTokens {
    val Navy = Color(0xFF102D51)
    val DeepTeal = Color(0xFF124E68)
    val Teal = Color(0xFF087F79)
    val Blue = Color(0xFF2677A0)
    val Gold = Color(0xFFC19945)
    val Muted = Color(0xFF6B7B8C)
    val Border = Color(0xFFDFE8EA)
    val Background = EmployeeV2Palette.Background
    val Green = EmployeeV2Palette.Green
    val Amber = EmployeeV2Palette.Amber
    val Red = EmployeeV2Palette.Red
}

@Composable
fun ClientDashboardScreen(
    snapshot: BootstrapSnapshot,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val runtime = remember { MobileRuntime.from(context.applicationContext) }
    val clientApi = remember { ClientDashboardApi() }
    val scope = rememberCoroutineScope()

    var state by remember { mutableStateOf(ClientDashboardState()) }
    var loading by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var selectedSiteId by remember { mutableStateOf<Int?>(null) }
    var activeTab by remember { mutableIntStateOf(0) }
    var showSiteMenu by remember { mutableStateOf(false) }
    var showEditSiteDialog by remember { mutableStateOf(false) }
    var showAddEmployeeDialog by remember { mutableStateOf(false) }
    var showAddUserDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var selectedEmployee by remember { mutableStateOf<ClientEmployeeItem?>(null) }
    var editingEmployee by remember { mutableStateOf<ClientEmployeeItem?>(null) }
    var patrolOverview by remember(selectedSiteId) { mutableStateOf<ClientPatrolOverview?>(null) }
    var patrolLoading by remember(selectedSiteId) { mutableStateOf(false) }
    var payrollPeriods by remember(selectedSiteId) { mutableStateOf<List<ClientPayrollPeriodItem>?>(null) }
    var payrollLoading by remember(selectedSiteId) { mutableStateOf(false) }
    var employeeQuery by remember { mutableStateOf("") }
    var employeeActiveFilter by remember { mutableStateOf(true) }
    var attendanceMode by remember { mutableIntStateOf(0) } // 0=Live, 1=Tidak Hadir, 2=Rentang
    var rangeFrom by remember { mutableStateOf("") }
    var rangeTo by remember { mutableStateOf("") }
    var rangeItems by remember { mutableStateOf<List<ClientAttendanceRangeItem>>(emptyList()) }
    var rangeLoading by remember { mutableStateOf(false) }
    val capDraft = remember { mutableStateMapOf<String, Boolean>() }
    var approvalStage by remember { mutableStateOf("overtime") } // "overtime" | "izin"
    var izinSubTab by remember { mutableStateOf("all") }
    var capabilityCardExpanded by remember { mutableStateOf(false) }
    val izinFacilities = remember(state.capabilities) {
        val catalogDefaults = listOf(
            "leave.annual" to "Cuti Tahunan",
            "leave.sick" to "Sakit",
            "leave.permission" to "Izin",
            "leave.special" to "Izin Khusus",
            "leave.unpaid" to "Cuti Tidak Dibayar",
        )
        val enabledCaps = state.capabilities.filter { cap ->
            cap.key in catalogDefaults.map { it.first } && cap.enabled
        }
        buildList {
            add("all" to "Semua")
            if (enabledCaps.isNotEmpty()) {
                enabledCaps.forEach { cap ->
                    val idLabel = catalogDefaults.firstOrNull { it.first == cap.key }?.second ?: cap.label
                    add(cap.key to idLabel)
                }
            } else {
                addAll(catalogDefaults)
            }
        }
    }

    fun notify(msg: String, isError: Boolean = false) {
        feedback = msg
        feedbackIsError = isError
    }

    fun load(siteId: Int? = selectedSiteId) {
        scope.launch {
            loading = true
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(snapshot.accountReference) { session ->
                    clientApi.fetchDashboard(
                        accessToken = session.accessToken,
                        deviceSessionId = session.deviceSessionId,
                        siteId = siteId,
                    )
                }
            }
            when (result) {
                is MobileResult.Success -> {
                    val loaded = result.value
                    state = loaded
                    selectedSiteId = loaded.site?.id
                    if (rangeFrom.isBlank()) rangeFrom = loaded.today
                    if (rangeTo.isBlank()) rangeTo = loaded.today
                    capDraft.clear()
                    loaded.capabilities.forEach { capDraft[it.key] = it.enabled }
                    feedback = null
                    feedbackIsError = false
                }
                is MobileResult.Failure -> {
                    notify(result.error.message, true)
                }
            }
            loading = false
        }
    }

    LaunchedEffect(snapshot.accountReference) {
        load(null)
    }

    val tabs = remember(state.policy) {
        buildList {
            add(0 to "Utama")
            if (state.policy.izinOvertime || state.policy.izinKehadiran) {
                add(1 to "Approval")
            }
            add(2 to "Pegawai")
            add(3 to "Reports")
            if (state.policy.guardTour || state.policy.patrolOps) {
                add(4 to "Patroli")
            }
            if (state.policy.payroll) {
                add(5 to "Payroll")
            }
            add(6 to "Settings")
        }
    }

    val isClientAdmin = snapshot.roles.contains("client_admin")

    HrisEmployeeV2Theme {
        Scaffold(
            containerColor = ClientThemeTokens.Background,
            bottomBar = {
                NavigationBar(containerColor = Color.White, tonalElevation = 4.dp) {
                    tabs.forEach { (tabId, label) ->
                        val selected = activeTab == tabId
                        NavigationBarItem(
                            selected = selected,
                            onClick = { activeTab = tabId },
                            icon = {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) ClientThemeTokens.Navy else Color(0xFFEEF3F1))
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                ) {
                                    val glyph = when (tabId) {
                                        0 -> AttendanceGlyph.Apps
                                        1 -> AttendanceGlyph.Clock
                                        2 -> AttendanceGlyph.Person
                                        3 -> AttendanceGlyph.Chart
                                        4 -> AttendanceGlyph.Shield
                                        5 -> AttendanceGlyph.Records
                                        else -> AttendanceGlyph.Document
                                    }
                                    AttendanceIcon(
                                        icon = glyph,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (selected) Color.White else ClientThemeTokens.Navy,
                                    )
                                }
                            },
                            label = {
                                Text(
                                    label,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color.White,
                                selectedTextColor = ClientThemeTokens.Navy,
                                unselectedTextColor = ClientThemeTokens.Muted,
                                indicatorColor = Color.Transparent,
                            ),
                        )
                    }
                }
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Top Brand Bar (Matches Employee AttendanceDesign.kt)
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, ClientThemeTokens.Border),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFF5D6))),
                                ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.gmi_logo),
                                    contentDescription = "Logo Group Mitra Indonesia",
                                    modifier = Modifier.size(38.dp),
                                )
                                Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(
                                        state.tenantName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = ClientThemeTokens.Navy,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "HRIS MOBILE CLIENT",
                                        fontSize = 10.sp,
                                        letterSpacing = 1.6.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ClientThemeTokens.Teal,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SmallHeaderIconPill(AttendanceGlyph.Refresh, "Sinkronkan") { load(selectedSiteId) }
                                    SmallHeaderIconPill(AttendanceGlyph.Exit, "Keluar", isDanger = true, onClick = onLogout)
                                }
                            }
                        }
                    }
                }

                // 2. Navy-to-Teal Executive Hero Banner (Matches Employee AttendanceDesign.kt)
                item {
                    Surface(shape = RoundedCornerShape(22.dp), color = ClientThemeTokens.Navy) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(ClientThemeTokens.Navy, ClientThemeTokens.DeepTeal, ClientThemeTokens.Teal),
                                    ),
                                )
                                .padding(16.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            state.clientName,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 18.sp,
                                        )
                                        Text(
                                            "PIC: ${snapshot.displayName} • ${state.today.ifBlank { "-" }}",
                                            color = Color(0xFFCBD5E1),
                                            fontSize = 12.sp,
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Color.White.copy(alpha = 0.16f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            "${state.kpis.presentToday}/${state.kpis.totalEmployees} Hadir",
                                            color = Color(0xFF9EF0BF),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color.White.copy(alpha = 0.14f),
                                            modifier = Modifier.clickable(enabled = state.availableSites.size > 1) {
                                                showSiteMenu = true
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(0xFF34D399)),
                                                )
                                                Text(
                                                    state.site?.name ?: "Memuat site...",
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 12.sp,
                                                )
                                                if (state.availableSites.size > 1) {
                                                    Text("▼", color = Color(0xFF93C5FD), fontSize = 10.sp)
                                                }
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = showSiteMenu,
                                            onDismissRequest = { showSiteMenu = false },
                                        ) {
                                            state.availableSites.forEach { s ->
                                                DropdownMenuItem(
                                                    text = { Text(s.name) },
                                                    onClick = {
                                                        showSiteMenu = false
                                                        load(s.id)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        "Kehadiran ${state.kpis.onTimeRate}%",
                                        color = ClientThemeTokens.Gold,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.mustChangePassword) {
                    item {
                        ClientCard(backgroundColor = Color(0xFFFFF7ED), borderColor = Color(0xFFFDBA74)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "Password masih default. Segera ganti password akun Anda.",
                                    modifier = Modifier.weight(1f),
                                    fontSize = 12.sp,
                                    color = Color(0xFF9A3412),
                                    fontWeight = FontWeight.SemiBold,
                                )
                                TextButton(onClick = { showChangePasswordDialog = true }) {
                                    Text("Ganti", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                feedback?.let { msg ->
                    item {
                        ClientCard(
                            backgroundColor = if (feedbackIsError) Color(0xFFFEF2F2) else Color(0xFFECFDF5),
                            borderColor = if (feedbackIsError) Color(0xFFFCA5A5) else Color(0xFF6EE7B7),
                        ) {
                            Text(
                                msg,
                                color = if (feedbackIsError) Color(0xFF991B1B) else Color(0xFF065F46),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                if (loading && state.site == null) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ClientThemeTokens.Navy)
                        }
                    }
                } else if (state.site == null) {
                    item {
                        ClientCard(backgroundColor = Color(0xFFFEF2F2), borderColor = Color(0xFFFCA5A5)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Gagal Memuat Data Client", fontWeight = FontWeight.Bold, color = Color(0xFF991B1B))
                                Text(
                                    feedback ?: "Pastikan koneksi internet aktif dan coba muat ulang.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF7F1D1D),
                                )
                                Button(
                                    onClick = { load(selectedSiteId) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Navy),
                                ) { Text("Muat Ulang") }
                            }
                        }
                    }
                } else {
                    when (activeTab) {
                        0 -> {
                            item {
                                SectionHeader("Ringkasan Operasional", "Data langsung site ${state.site?.name ?: "-"}")
                            }
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ClientKpiCard(
                                        label = "TOTAL PEGAWAI",
                                        value = state.kpis.totalEmployees.toString(),
                                        meta = "Assignment aktif",
                                        accent = ClientThemeTokens.Blue,
                                        modifier = Modifier.weight(1f).clickable { activeTab = 2 },
                                    )
                                    ClientKpiCard(
                                        label = "HADIR HARI INI",
                                        value = "${state.kpis.presentToday} (${state.kpis.onTimeRate}%)",
                                        meta = "Sudah check-in",
                                        accent = ClientThemeTokens.Green,
                                        modifier = Modifier.weight(1f).clickable { activeTab = 3 },
                                    )
                                }
                            }
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ClientKpiCard(
                                        label = "TERLAMBAT",
                                        value = state.kpis.lateToday.toString(),
                                        meta = "Melewati batas",
                                        accent = ClientThemeTokens.Amber,
                                        modifier = Modifier.weight(1f).clickable { activeTab = 3 },
                                    )
                                    ClientKpiCard(
                                        label = "BELUM HADIR",
                                        value = state.kpis.absentToday.toString(),
                                        meta = "Sakit / Izin / Alpa",
                                        accent = ClientThemeTokens.Red,
                                        modifier = Modifier.weight(1f).clickable {
                                            if (tabs.any { it.first == 1 }) activeTab = 1
                                        },
                                    )
                                }
                            }
                            state.site?.let { site ->
                                item {
                                    ClientCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("Profil & Geofence Site", fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                                Text(site.name, fontSize = 13.sp, color = ClientThemeTokens.Teal, fontWeight = FontWeight.SemiBold)
                                            }
                                            if (state.canManageSite) {
                                                Button(
                                                    onClick = { showEditSiteDialog = true },
                                                    colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Navy),
                                                ) { Text("Edit Site") }
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        InfoRow("Timezone", site.timezone)
                                        InfoRow("Radius Geofence", "${site.radiusMeters} meter")
                                        InfoRow("Koordinat", "${site.latitude ?: "-"}, ${site.longitude ?: "-"}")
                                        if (site.notes.isNotBlank()) InfoRow("Catatan", site.notes)
                                    }
                                }
                            }
                            state.contract?.let { c ->
                                item {
                                    ClientCard {
                                        Text("Kontrak & SLA Client", fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                        Spacer(Modifier.height(6.dp))
                                        InfoRow("No. Kontrak", c.contractNo)
                                        InfoRow("Periode", "${c.startDate} s/d ${c.endDate}")
                                        if (c.slaSummary.isNotBlank()) InfoRow("SLA", c.slaSummary)
                                    }
                                }
                            }
                            item {
                                ClientCard {
                                    Text("Fasilitas Portal Aktif", fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusTag("Edit Site", state.policy.editSite)
                                        StatusTag("Tambah Pegawai", state.policy.tambahPegawai)
                                        StatusTag("Employee Capability", state.policy.editPolicy)
                                        StatusTag("Info Hadir", state.policy.izinKehadiran)
                                        StatusTag("Overtime", state.policy.izinOvertime)
                                        StatusTag("Report Hadir", true)
                                        StatusTag("Patrol Ops", state.policy.patrolOps)
                                        StatusTag("Guard Tour", state.policy.guardTour)
                                        StatusTag("Payroll", state.policy.payroll)
                                    }
                                }
                            }
                        }

                        1 -> {
                            item {
                                SectionHeader("Approval Client", "Persetujuan overtime & fasilitas izin")
                            }
                            // 2 main toggle buttons sharing the same stage (Teal Level 1)
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "overtime" to if (state.kpis.overtimePending > 0) "Overtime (${state.kpis.overtimePending})" else "Overtime",
                                        "izin" to "Izin Approval",
                                    ).forEach { (key, label) ->
                                        val active = approvalStage == key
                                        Surface(
                                            onClick = { approvalStage = key },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (active) ClientThemeTokens.Teal else Color.White,
                                            border = BorderStroke(1.dp, if (active) ClientThemeTokens.Teal else Color(0xFFCBD5E1)),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                                Text(
                                                    label,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.5.sp,
                                                    color = if (active) Color.White else ClientThemeTokens.Navy,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (approvalStage == "overtime") {
                                if (state.policy.izinOvertime) {
                                    item {
                                        ClientOvertimeApprovalCard(
                                            accountReference = snapshot.accountReference,
                                            siteId = state.site?.id ?: 0,
                                            auth = runtime.auth,
                                            clientApi = clientApi,
                                            onFeedback = { msg, err -> notify(msg, err) },
                                            onChanged = { load(selectedSiteId) },
                                        )
                                    }
                                } else {
                                    item {
                                        ClientCard {
                                            Text("Approval Overtime Nonaktif", fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "Fitur approval Overtime belum diaktifkan pada Policy Dashboard Client untuk client ini.",
                                                fontSize = 12.sp,
                                                color = ClientThemeTokens.Muted,
                                            )
                                        }
                                    }
                                }
                            } else {
                                item {
                                    ClientCard {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("Approval Izin / Cuti", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ClientThemeTokens.Navy)
                                                StatusTag("Mock · Delegasi Client", true)
                                            }
                                            // Level 2 Sub-buttons (Navy): semua fasilitas izin yang tersedia
                                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                izinFacilities.forEach { (key, label) ->
                                                    val active = izinSubTab == key
                                                    Surface(
                                                        onClick = { izinSubTab = key },
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = if (active) ClientThemeTokens.Navy else Color(0xFFF8FAFC),
                                                        border = BorderStroke(1.dp, if (active) ClientThemeTokens.Navy else Color(0xFFCBD5E1)),
                                                    ) {
                                                        Text(
                                                            label,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            fontSize = 11.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (active) Color.White else ClientThemeTokens.Navy,
                                                        )
                                                    }
                                                }
                                            }
                                            val activeFacilityLabel = izinFacilities.firstOrNull { it.first == izinSubTab }?.second ?: "Semua"
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = Color(0xFFF8FAFC),
                                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        "Kategori: $activeFacilityLabel",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.5.sp,
                                                        color = ClientThemeTokens.Navy,
                                                    )
                                                    Text(
                                                        if (state.policy.izinKehadiran)
                                                            "Siap menerima delegasi approval izin dari Admin ke Client PIC (bukan Danru/Admin) saat kebijakan delegasi aktif. Saat ini masih berstatus mock/preview."
                                                        else
                                                            "Fasilitas Izin Kehadiran belum diaktifkan pada Policy Dashboard Client.",
                                                        fontSize = 12.sp,
                                                        color = ClientThemeTokens.Muted,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SectionHeader("Pegawai Site", "${state.employees.size} personel terdaftar")
                                    if (state.canAddEmployees) {
                                        Button(
                                            onClick = { showAddEmployeeDialog = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Teal),
                                        ) { Text("+ Tambah") }
                                    }
                                }
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = employeeActiveFilter, onClick = { employeeActiveFilter = true }, label = { Text("Aktif") })
                                    FilterChip(selected = !employeeActiveFilter, onClick = { employeeActiveFilter = false }, label = { Text("Nonaktif") })
                                }
                            }
                            item {
                                OutlinedTextField(
                                    value = employeeQuery,
                                    onValueChange = { employeeQuery = it },
                                    label = { Text("Cari nama / NIP / email") },
                                    modifier = Modifier.fillMaxWidth(),
                                    singleLine = true,
                                )
                            }
                            val filtered = state.employees.filter {
                                it.isActive == employeeActiveFilter && (
                                    employeeQuery.isBlank() ||
                                        it.name.contains(employeeQuery, true) ||
                                        it.employeeNumber.contains(employeeQuery, true) ||
                                        it.email.contains(employeeQuery, true)
                                    )
                            }
                            items(filtered, key = { "${it.id}-${it.email}" }) { emp ->
                                ClientCard(modifier = Modifier.clickable { selectedEmployee = emp }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(emp.name, fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                            Text("${emp.employeeNumber} • ${emp.email}", fontSize = 12.sp, color = ClientThemeTokens.Muted)
                                        }
                                        StatusTag(if (emp.isActive) "Aktif" else "Nonaktif", emp.isActive)
                                    }
                                }
                            }
                        }

                        3 -> {
                            item {
                                SectionHeader("Reports Kehadiran", "Monitoring presensi live, izin/sakit & rentang tanggal")
                            }
                            if (state.policy.izinKehadiran) {
                                item {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ClientKpiCard("SAKIT", state.kpis.leaveSakit.toString(), "Hari ini", ClientThemeTokens.Blue, Modifier.weight(1f))
                                        ClientKpiCard("IZIN", state.kpis.leaveIzin.toString(), "Hari ini", ClientThemeTokens.Green, Modifier.weight(1f))
                                        ClientKpiCard("PENDING", state.kpis.leavePending.toString(), "Approval", ClientThemeTokens.Amber, Modifier.weight(1f))
                                    }
                                }
                            }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(selected = attendanceMode == 0, onClick = { attendanceMode = 0 }, label = { Text("Hadir Live") })
                                    FilterChip(selected = attendanceMode == 1, onClick = { attendanceMode = 1 }, label = { Text("Tidak Hadir") })
                                    FilterChip(selected = attendanceMode == 2, onClick = { attendanceMode = 2 }, label = { Text("Rentang Tanggal") })
                                }
                            }
                            when (attendanceMode) {
                                0 -> {
                                    if (state.attendanceRecords.isEmpty()) {
                                        item { ClientCard { Text("Belum ada check-in hari ini.", color = ClientThemeTokens.Muted) } }
                                    } else {
                                        items(state.attendanceRecords) { rec ->
                                            ClientCard {
                                                Text(rec.employee, fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                                Text(
                                                    "In/Out: ${rec.checkIn} - ${rec.checkOut} • ${rec.method.uppercase()} (${rec.riskLevel})",
                                                    fontSize = 12.sp,
                                                    color = ClientThemeTokens.Muted,
                                                )
                                            }
                                        }
                                    }
                                }
                                1 -> {
                                    if (state.absentEmployees.isEmpty()) {
                                        item { ClientCard { Text("Semua pegawai aktif sudah check-in.", color = ClientThemeTokens.Muted) } }
                                    } else {
                                        items(state.absentEmployees) { abs ->
                                            ClientCard {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(abs.employee, fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                                    Text(abs.note, fontSize = 12.sp, color = ClientThemeTokens.Red)
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    item {
                                        ClientCard {
                                            OutlinedTextField(value = rangeFrom, onValueChange = { rangeFrom = it }, label = { Text("Dari (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                                            Spacer(Modifier.height(8.dp))
                                            OutlinedTextField(value = rangeTo, onValueChange = { rangeTo = it }, label = { Text("Sampai (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                                            Spacer(Modifier.height(8.dp))
                                            Button(
                                                modifier = Modifier.fillMaxWidth(),
                                                colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Navy),
                                                onClick = {
                                                    val siteId = state.site?.id ?: return@Button
                                                    scope.launch {
                                                        rangeLoading = true
                                                        val res = withContext(Dispatchers.IO) {
                                                            runtime.auth.authorized(snapshot.accountReference) { session ->
                                                                clientApi.fetchAttendanceRange(session.accessToken, session.deviceSessionId, siteId, rangeFrom.trim(), rangeTo.trim())
                                                            }
                                                        }
                                                        when (res) {
                                                            is MobileResult.Success -> rangeItems = res.value
                                                            is MobileResult.Failure -> notify(res.error.message, true)
                                                        }
                                                        rangeLoading = false
                                                    }
                                                },
                                            ) { Text(if (rangeLoading) "Memuat..." else "Terapkan Filter") }
                                        }
                                    }
                                    items(rangeItems) { item ->
                                        ClientCard {
                                            Text(item.employee, fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                            Text("${item.date} ${item.time} • ${item.action} • ${item.method} (${item.riskLevel})", fontSize = 12.sp, color = ClientThemeTokens.Muted)
                                        }
                                    }
                                }
                            }
                        }

                        4 -> {
                            val currentSiteId = state.site?.id ?: 0
                            item {
                                LaunchedEffect(activeTab, currentSiteId) {
                                    if (currentSiteId > 0 && patrolOverview == null && !patrolLoading) {
                                        patrolLoading = true
                                        val res = withContext(Dispatchers.IO) {
                                            runtime.auth.authorized(snapshot.accountReference) { session ->
                                                clientApi.fetchPatrolOverview(session.accessToken, session.deviceSessionId, currentSiteId)
                                            }
                                        }
                                        when (res) {
                                            is MobileResult.Success -> patrolOverview = res.value
                                            is MobileResult.Failure -> notify(res.error.message, true)
                                        }
                                        patrolLoading = false
                                    }
                                }
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SectionHeader("Patroli", "Guard Tour & Patrol Ops")
                                    OutlinedButton(
                                        enabled = !patrolLoading && currentSiteId > 0,
                                        onClick = {
                                            scope.launch {
                                                patrolLoading = true
                                                val res = withContext(Dispatchers.IO) {
                                                    runtime.auth.authorized(snapshot.accountReference) { session ->
                                                        clientApi.fetchPatrolOverview(session.accessToken, session.deviceSessionId, currentSiteId)
                                                    }
                                                }
                                                when (res) {
                                                    is MobileResult.Success -> patrolOverview = res.value
                                                    is MobileResult.Failure -> notify(res.error.message, true)
                                                }
                                                patrolLoading = false
                                            }
                                        },
                                    ) { Text(if (patrolLoading) "..." else "Refresh", fontSize = 11.5.sp) }
                                }
                            }
                            if (patrolLoading && patrolOverview == null) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = ClientThemeTokens.Navy)
                                    }
                                }
                            }
                            val po = patrolOverview
                            if (state.policy.guardTour && po != null) {
                                item {
                                    ClientCard {
                                        Text("Guard Tour", fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                        Text(
                                            "Rute: ${po.routeName ?: "Default Site"} • ${po.checkpointsCount} titik • ${po.scansToday} scan hari ini",
                                            fontSize = 12.sp,
                                            color = ClientThemeTokens.Teal,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (po.checkpoints.isEmpty()) {
                                            Spacer(Modifier.height(6.dp))
                                            Text("Belum ada checkpoint Guard Tour pada site ini.", fontSize = 12.sp, color = ClientThemeTokens.Muted)
                                        } else {
                                            Spacer(Modifier.height(8.dp))
                                            po.checkpoints.forEach { cp ->
                                                Row(
                                                    Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Text("${cp.sequenceOrder}. ${cp.name}", fontSize = 12.sp, color = ClientThemeTokens.Navy)
                                                    StatusTag(cp.status.uppercase(), cp.status.equals("scanned", true))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (state.policy.patrolOps && po != null) {
                                item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ClientKpiCard("TOTAL LOG", po.totalEvents.toString(), "Patrol Ops", ClientThemeTokens.Blue, Modifier.weight(1f))
                                        ClientKpiCard("OPEN", po.openEvents.toString(), "Aktif", ClientThemeTokens.Amber, Modifier.weight(1f))
                                        ClientKpiCard("CRITICAL", po.criticalEvents.toString(), "Eskalasi", ClientThemeTokens.Red, Modifier.weight(1f))
                                    }
                                }
                                if (po.events.isEmpty()) {
                                    item {
                                        ClientCard {
                                            Text("Belum ada log Patroli Ops pada site ini.", fontSize = 12.sp, color = ClientThemeTokens.Muted)
                                        }
                                    }
                                } else {
                                    items(po.events, key = { it.id }) { ev ->
                                        ClientCard {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text("${ev.category.uppercase()} · ${ev.employeeName}", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = ClientThemeTokens.Navy)
                                                StatusTag(ev.status.uppercase(), ev.status.equals("resolved", true) || ev.status.equals("closed", true))
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(ev.note, fontSize = 12.sp, color = ClientThemeTokens.Muted)
                                            if (ev.createdAt.isNotBlank()) {
                                                Text("${ev.severity.uppercase()} • ${ev.createdAt}", fontSize = 10.5.sp, color = ClientThemeTokens.Muted)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        5 -> {
                            val currentSiteId = state.site?.id ?: 0
                            item {
                                LaunchedEffect(activeTab, currentSiteId) {
                                    if (currentSiteId > 0 && payrollPeriods == null && !payrollLoading) {
                                        payrollLoading = true
                                        val res = withContext(Dispatchers.IO) {
                                            runtime.auth.authorized(snapshot.accountReference) { session ->
                                                clientApi.fetchPayrollStatus(session.accessToken, session.deviceSessionId, currentSiteId)
                                            }
                                        }
                                        when (res) {
                                            is MobileResult.Success -> payrollPeriods = res.value
                                            is MobileResult.Failure -> notify(res.error.message, true)
                                        }
                                        payrollLoading = false
                                    }
                                }
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SectionHeader("Payroll Project", "Kesiapan periode Attendance → Timesheet → Overtime")
                                    OutlinedButton(
                                        enabled = !payrollLoading && currentSiteId > 0,
                                        onClick = {
                                            scope.launch {
                                                payrollLoading = true
                                                val res = withContext(Dispatchers.IO) {
                                                    runtime.auth.authorized(snapshot.accountReference) { session ->
                                                        clientApi.fetchPayrollStatus(session.accessToken, session.deviceSessionId, currentSiteId)
                                                    }
                                                }
                                                when (res) {
                                                    is MobileResult.Success -> payrollPeriods = res.value
                                                    is MobileResult.Failure -> notify(res.error.message, true)
                                                }
                                                payrollLoading = false
                                            }
                                        },
                                    ) { Text(if (payrollLoading) "..." else "Refresh", fontSize = 11.5.sp) }
                                }
                            }
                            if (payrollLoading && payrollPeriods == null) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = ClientThemeTokens.Navy)
                                    }
                                }
                            } else if (payrollPeriods.orEmpty().isEmpty()) {
                                item {
                                    ClientCard {
                                        Text("Belum ada periode timesheet/payroll untuk site ini.", fontSize = 12.5.sp, color = ClientThemeTokens.Muted)
                                    }
                                }
                            } else {
                                items(payrollPeriods.orEmpty(), key = { it.id }) { p ->
                                    ClientCard {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${p.periodStart} s/d ${p.periodEnd}", fontWeight = FontWeight.Bold, color = ClientThemeTokens.Navy)
                                            StatusTag(p.timesheetStatus.uppercase(), p.timesheetStatus.equals("locked", true) || p.timesheetStatus.equals("approved", true))
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        InfoRow("Status Timesheet", p.timesheetStatus)
                                        InfoRow("Status Overtime", p.overtimeStatus)
                                        if (!p.lockedAt.isNullOrBlank()) InfoRow("Dikunci Pada", p.lockedAt)
                                    }
                                }
                            }
                        }

                        6 -> {
                            item {
                                SectionHeader("Settings Client", "Manajemen user, password, dan capability site")
                            }
                            // Kartu 1 (Open): Pengaturan User & Role Client
                            item {
                                ClientCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text("Pengaturan User & Role", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = ClientThemeTokens.Navy)
                                                Text("${state.clientUsers.size} user client terdaftar (maks. 2)", fontSize = 11.5.sp, color = ClientThemeTokens.Muted)
                                            }
                                            if (isClientAdmin) {
                                                Button(
                                                    onClick = { showAddUserDialog = true },
                                                    colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Teal),
                                                ) { Text("+ User") }
                                            }
                                        }
                                        if (state.clientUsers.isEmpty()) {
                                            Text("Belum ada user client.", fontSize = 12.sp, color = ClientThemeTokens.Muted)
                                        } else {
                                            state.clientUsers.forEach { cu ->
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = Color(0xFFF8FAFC),
                                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(cu.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ClientThemeTokens.Navy)
                                                            Text("${cu.email} • ${cu.role}", fontSize = 11.5.sp, color = ClientThemeTokens.Muted)
                                                        }
                                                        if (isClientAdmin) {
                                                            OutlinedButton(
                                                                onClick = {
                                                                    val siteId = state.site?.id ?: return@OutlinedButton
                                                                    scope.launch {
                                                                        val res = withContext(Dispatchers.IO) {
                                                                            runtime.auth.authorized(snapshot.accountReference) { session ->
                                                                                clientApi.toggleClientUser(session.accessToken, session.deviceSessionId, siteId, cu.id)
                                                                            }
                                                                        }
                                                                        when (res) {
                                                                            is MobileResult.Success -> { notify(res.value); load(siteId) }
                                                                            is MobileResult.Failure -> notify(res.error.message, true)
                                                                        }
                                                                    }
                                                                },
                                                            ) { Text(if (cu.isActive) "Aktif" else "Nonaktif") }
                                                        } else {
                                                            StatusTag(if (cu.isActive) "Aktif" else "Nonaktif", cu.isActive)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            // Kartu 2 (Open): Pengaturan Password & Keamanan
                            item {
                                ClientCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Pengaturan Password & Keamanan", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = ClientThemeTokens.Navy)
                                        Text(
                                            if (state.mustChangePassword) "Password akun masih default. Segera ganti untuk keamanan." else "Kelola kata sandi akses akun Client.",
                                            fontSize = 12.sp,
                                            color = if (state.mustChangePassword) ClientThemeTokens.Amber else ClientThemeTokens.Muted,
                                        )
                                        Button(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Navy),
                                            onClick = { showChangePasswordDialog = true },
                                        ) { Text("Ganti Password") }
                                    }
                                }
                            }
                            // Kartu 3 (Collapsed by default): Employee Capability
                            if (state.policy.editPolicy) {
                                item {
                                    val enabledCapCount = state.capabilities.count { capDraft[it.key] ?: it.enabled }
                                    ClientCard {
                                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable { capabilityCardExpanded = !capabilityCardExpanded },
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text("Employee Capability (Site Policy)", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = ClientThemeTokens.Navy)
                                                    Text("$enabledCapCount/${state.capabilities.size} fasilitas aktif", fontSize = 11.5.sp, color = ClientThemeTokens.Muted)
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = Color(0xFFF1F5F9),
                                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                                ) {
                                                    Text(
                                                        if (capabilityCardExpanded) "▲ Tutup" else "▼ Buka",
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ClientThemeTokens.Navy,
                                                    )
                                                }
                                            }
                                            if (capabilityCardExpanded) {
                                                state.capabilities.forEach { cap ->
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = Color(0xFFF8FAFC),
                                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(cap.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ClientThemeTokens.Navy)
                                                                Text(cap.domain, fontSize = 11.sp, color = ClientThemeTokens.Muted)
                                                            }
                                                            Switch(
                                                                checked = capDraft[cap.key] ?: cap.enabled,
                                                                enabled = state.canManagePolicies,
                                                                onCheckedChange = { checked -> capDraft[cap.key] = checked },
                                                                colors = SwitchDefaults.colors(checkedTrackColor = ClientThemeTokens.Teal),
                                                            )
                                                        }
                                                    }
                                                }
                                                if (state.canManagePolicies) {
                                                    Button(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Teal),
                                                        onClick = {
                                                            val siteId = state.site?.id ?: return@Button
                                                            scope.launch {
                                                                val res = withContext(Dispatchers.IO) {
                                                                    runtime.auth.authorized(snapshot.accountReference) { session ->
                                                                        clientApi.saveCapabilities(
                                                                            session.accessToken, session.deviceSessionId,
                                                                            siteId, state.today, capDraft.toMap(), state.capabilityRevision,
                                                                        )
                                                                    }
                                                                }
                                                                when (res) {
                                                                    is MobileResult.Success -> {
                                                                        val (msg, rev) = res.value
                                                                        notify(msg)
                                                                        state = state.copy(capabilityRevision = rev ?: state.capabilityRevision)
                                                                    }
                                                                    is MobileResult.Failure -> notify(res.error.message, true)
                                                                }
                                                            }
                                                        },
                                                    ) { Text("Simpan Employee Capability") }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeSite = state.site
    if (showEditSiteDialog && activeSite != null) {
        var name by remember(activeSite.id) { mutableStateOf(activeSite.name) }
        var timezone by remember(activeSite.id) { mutableStateOf(activeSite.timezone) }
        var lat by remember(activeSite.id) { mutableStateOf(activeSite.latitude?.toString().orEmpty()) }
        var lon by remember(activeSite.id) { mutableStateOf(activeSite.longitude?.toString().orEmpty()) }
        var radius by remember(activeSite.id) { mutableStateOf(activeSite.radiusMeters.toString()) }
        var notes by remember(activeSite.id) { mutableStateOf(activeSite.notes) }

        AlertDialog(
            onDismissRequest = { showEditSiteDialog = false },
            title = { Text("Edit Site") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Site") })
                    OutlinedTextField(value = timezone, onValueChange = { timezone = it }, label = { Text("Timezone") })
                    OutlinedTextField(value = lat, onValueChange = { lat = it }, label = { Text("Latitude") })
                    OutlinedTextField(value = lon, onValueChange = { lon = it }, label = { Text("Longitude") })
                    OutlinedTextField(value = radius, onValueChange = { radius = it }, label = { Text("Radius (m)") })
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val latNum = lat.toDoubleOrNull()
                    val lonNum = lon.toDoubleOrNull()
                    val radNum = radius.toIntOrNull()
                    if (name.isBlank() || latNum == null || lonNum == null || radNum == null || radNum <= 0) {
                        notify("Lengkapi nama, koordinat, dan radius site dengan benar.", true)
                        return@Button
                    }
                    showEditSiteDialog = false
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runtime.auth.authorized(snapshot.accountReference) { session ->
                                clientApi.updateSite(
                                    session.accessToken, session.deviceSessionId, activeSite.id,
                                    name.trim(), timezone.trim().ifBlank { "Asia/Jakarta" }, latNum, lonNum, radNum, notes.trim(),
                                )
                            }
                        }
                        when (res) {
                            is MobileResult.Success -> { notify(res.value); load(activeSite.id) }
                            is MobileResult.Failure -> notify(res.error.message, true)
                        }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showEditSiteDialog = false }) { Text("Batal") } },
        )
    }

    if (showAddEmployeeDialog && activeSite != null) {
        var nip by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var hp by remember { mutableStateOf("") }
        var addr by remember { mutableStateOf("") }
        var gender by remember { mutableStateOf("Laki-laki") }
        var marital by remember { mutableStateOf("Belum menikah") }
        var jobTitle by remember { mutableStateOf("") }
        var startDate by remember { mutableStateOf(state.today) }

        AlertDialog(
            onDismissRequest = { showAddEmployeeDialog = false },
            title = { Text("Tambah Pegawai") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nip, onValueChange = { nip = it }, label = { Text("NIP") })
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama") })
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") })
                    OutlinedTextField(value = hp, onValueChange = { hp = it }, label = { Text("No HP") })
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Alamat") })
                    OutlinedTextField(value = gender, onValueChange = { gender = it }, label = { Text("Jenis Kelamin") })
                    OutlinedTextField(value = marital, onValueChange = { marital = it }, label = { Text("Status Nikah") })
                    OutlinedTextField(value = jobTitle, onValueChange = { jobTitle = it }, label = { Text("Jabatan (Opsional)") })
                    OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Mulai (YYYY-MM-DD)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    showAddEmployeeDialog = false
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runtime.auth.authorized(snapshot.accountReference) { session ->
                                clientApi.createEmployee(
                                    session.accessToken, session.deviceSessionId, activeSite.id,
                                    nip.trim(), name.trim(), email.trim(), hp.trim(), addr.trim(),
                                    gender.trim(), marital.trim(), startDate.trim(), jobTitle.trim(),
                                )
                            }
                        }
                        when (res) {
                            is MobileResult.Success -> { notify(res.value); load(activeSite.id) }
                            is MobileResult.Failure -> notify(res.error.message, true)
                        }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddEmployeeDialog = false }) { Text("Batal") } },
        )
    }

    if (showAddUserDialog && activeSite != null) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("client_assistant") }
        var password by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddUserDialog = false },
            title = { Text("Tambah User Client") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama") })
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("client_assistant" to "Assist", "client_supervisor" to "Supv", "client_operational" to "Ops").forEach { (r, lbl) ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(lbl) })
                        }
                    }
                    OutlinedTextField(
                        value = password, onValueChange = { password = it },
                        label = { Text("Password Awal (min 6)") },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showAddUserDialog = false
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runtime.auth.authorized(snapshot.accountReference) { session ->
                                clientApi.createClientUser(session.accessToken, session.deviceSessionId, activeSite.id, name.trim(), email.trim(), role, password)
                            }
                        }
                        when (res) {
                            is MobileResult.Success -> { notify(res.value); load(activeSite.id) }
                            is MobileResult.Failure -> notify(res.error.message, true)
                        }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddUserDialog = false }) { Text("Batal") } },
        )
    }

    if (showChangePasswordDialog) {
        var curPw by remember { mutableStateOf("") }
        var newPw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("Ganti Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = curPw, onValueChange = { curPw = it },
                        label = { Text("Password Saat Ini") },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    OutlinedTextField(
                        value = newPw, onValueChange = { newPw = it },
                        label = { Text("Password Baru (min 6 karakter)") },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showChangePasswordDialog = false
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runtime.auth.authorized(snapshot.accountReference) { session ->
                                clientApi.changePassword(session.accessToken, session.deviceSessionId, curPw, newPw)
                            }
                        }
                        when (res) {
                            is MobileResult.Success -> {
                                notify(res.value)
                                state = state.copy(mustChangePassword = false)
                            }
                            is MobileResult.Failure -> notify(res.error.message, true)
                        }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showChangePasswordDialog = false }) { Text("Batal") } },
        )
    }

    selectedEmployee?.let { emp ->
        AlertDialog(
            onDismissRequest = { selectedEmployee = null },
            title = { Text(emp.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("NIP: ${emp.employeeNumber}")
                    Text("Email: ${emp.email}")
                    Text("No HP: ${emp.noHp.ifBlank { "-" }}")
                    Text("Alamat: ${emp.address.ifBlank { "-" }}")
                    Text("Gender: ${emp.gender.ifBlank { "-" }}")
                    Text("Status Nikah: ${emp.statusNikah.ifBlank { "-" }}")
                }
            },
            confirmButton = {
                if (state.canAddEmployees) {
                    Button(
                        onClick = {
                            editingEmployee = emp
                            selectedEmployee = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Navy),
                    ) { Text("Edit") }
                }
            },
            dismissButton = { TextButton(onClick = { selectedEmployee = null }) { Text("Tutup") } },
        )
    }

    editingEmployee?.let { emp ->
        val siteId = state.site?.id
        var nip by remember(emp.id) { mutableStateOf(emp.employeeNumber) }
        var name by remember(emp.id) { mutableStateOf(emp.name) }
        var email by remember(emp.id) { mutableStateOf(emp.email) }
        var hp by remember(emp.id) { mutableStateOf(emp.noHp) }
        var addr by remember(emp.id) { mutableStateOf(emp.address) }
        var gender by remember(emp.id) { mutableStateOf(emp.gender.ifBlank { "Laki-laki" }) }
        var marital by remember(emp.id) { mutableStateOf(emp.statusNikah.ifBlank { "Belum menikah" }) }
        var notes by remember(emp.id) { mutableStateOf(emp.notes) }

        AlertDialog(
            onDismissRequest = { editingEmployee = null },
            title = { Text("Edit Pegawai") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = nip, onValueChange = { nip = it }, label = { Text("NIP") })
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama") })
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") })
                    OutlinedTextField(value = hp, onValueChange = { hp = it }, label = { Text("No HP") })
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text("Alamat") })
                    OutlinedTextField(value = gender, onValueChange = { gender = it }, label = { Text("Jenis Kelamin") })
                    OutlinedTextField(value = marital, onValueChange = { marital = it }, label = { Text("Status Nikah") })
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan") })
                }
            },
            confirmButton = {
                Button(
                    enabled = siteId != null,
                    onClick = {
                        val sId = siteId ?: return@Button
                        editingEmployee = null
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runtime.auth.authorized(snapshot.accountReference) { session ->
                                    clientApi.updateEmployee(
                                        session.accessToken, session.deviceSessionId, sId, emp.id,
                                        nip.trim(), name.trim(), email.trim(), hp.trim(), addr.trim(),
                                        gender.trim(), marital.trim(), notes.trim(),
                                    )
                                }
                            }
                            when (res) {
                                is MobileResult.Success -> { notify(res.value); load(sId) }
                                is MobileResult.Failure -> notify(res.error.message, true)
                            }
                        }
                    },
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { editingEmployee = null }) { Text("Batal") } },
        )
    }
}

@Composable
private fun SmallHeaderIconPill(
    glyph: AttendanceGlyph,
    contentDescription: String,
    isDanger: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isDanger) Color(0xFFFEE2E2) else Color(0xFFE0F2FE),
        border = BorderStroke(1.dp, if (isDanger) Color(0xFFFCA5A5) else Color(0xFFBAE6FD)),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            AttendanceIcon(
                icon = glyph,
                modifier = Modifier.size(16.dp),
                tint = if (isDanger) Color(0xFF991B1B) else ClientThemeTokens.Navy,
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column {
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = ClientThemeTokens.Navy)
        Text(subtitle, fontSize = 12.sp, color = ClientThemeTokens.Muted)
    }
}

@Composable
private fun ClientCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color.White,
    borderColor: Color = ClientThemeTokens.Border,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp), content = content)
    }
}

@Composable
private fun ClientKpiCard(
    label: String,
    value: String,
    meta: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, ClientThemeTokens.Border),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accent),
            )
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = ClientThemeTokens.Muted)
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = ClientThemeTokens.Navy)
                Text(meta, fontSize = 11.sp, color = ClientThemeTokens.Muted)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 12.sp, color = ClientThemeTokens.Muted)
        Spacer(Modifier.width(8.dp))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ClientThemeTokens.Navy)
    }
}

@Composable
private fun StatusTag(label: String, enabled: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (enabled) Color(0xFFD1FAE5) else Color(0xFFF1F5F9),
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color(0xFF065F46) else ClientThemeTokens.Muted,
        )
    }
}
