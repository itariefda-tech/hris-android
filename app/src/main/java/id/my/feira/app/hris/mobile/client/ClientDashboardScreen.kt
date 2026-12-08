package id.my.feira.app.hris.mobile.client

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import id.my.feira.app.hris.mobile.auth.BootstrapSnapshot
import id.my.feira.app.hris.mobile.auth.SecureSessionStore
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientDashboardScreen(
    snapshot: BootstrapSnapshot,
    onLogout: () -> Unit,
) {
    val context = LocalContext.current
    val clientApi = remember { ClientDashboardApi() }
    val scope = rememberCoroutineScope()

    var state by remember { mutableStateOf(ClientDashboardState()) }
    var loading by remember { mutableStateOf(true) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var selectedSiteId by remember { mutableStateOf<Int?>(null) }
    var activeTab by remember { mutableIntStateOf(0) }
    var showSiteMenu by remember { mutableStateOf(false) }
    var showEditSiteDialog by remember { mutableStateOf(false) }
    var showAddEmployeeDialog by remember { mutableStateOf(false) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var selectedEmployee by remember { mutableStateOf<ClientEmployeeItem?>(null) }
    var employeeQuery by remember { mutableStateOf("") }
    var attendanceModeRange by remember { mutableStateOf(false) }
    var rangeFrom by remember { mutableStateOf("") }
    var rangeTo by remember { mutableStateOf("") }
    var rangeItems by remember { mutableStateOf<List<ClientAttendanceRangeItem>>(emptyList()) }
    var rangeLoading by remember { mutableStateOf(false) }
    val capDraft = remember { mutableStateMapOf<String, Boolean>() }

    fun load(siteId: Int? = selectedSiteId) {
        scope.launch {
            loading = true
            val creds = SecureSessionStore(context).load()
            if (creds == null) {
                feedback = "Sesi login tidak ditemukan. Silakan login ulang."
                loading = false
                return@launch
            }
            val result = clientApi.fetchDashboard(
                accessToken = creds.accessToken,
                deviceSessionId = creds.deviceSessionId,
                siteId = siteId,
            )
            result.onSuccess { loaded ->
                state = loaded
                selectedSiteId = loaded.site?.id
                if (rangeFrom.isBlank()) rangeFrom = loaded.today
                if (rangeTo.isBlank()) rangeTo = loaded.today
                capDraft.clear()
                loaded.capabilities.forEach { capDraft[it.key] = it.enabled }
                feedback = null
            }.onFailure { err ->
                feedback = err.message ?: "Gagal memuat Dashboard Client."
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
            if (state.policy.izinKehadiran || state.policy.izinOvertime || state.policy.editPolicy) {
                add(1 to "Info Hadir")
            }
            add(2 to "Pegawai")
            add(3 to "Kehadiran")
            if (state.policy.guardTour || state.policy.patrolOps) {
                add(4 to "Patroli")
            }
            if (state.policy.payroll) {
                add(5 to "Payroll")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.clientName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("${state.site?.name ?: "-"} • ${state.tenantName}", style = MaterialTheme.typography.bodySmall)
                    }
                },
                actions = {
                    if (state.availableSites.size > 1) {
                        Box {
                            TextButton(onClick = { showSiteMenu = true }) { Text("Site") }
                            DropdownMenu(expanded = showSiteMenu, onDismissRequest = { showSiteMenu = false }) {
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
                    }
                    TextButton(onClick = { showChangePasswordDialog = true }) { Text("Password") }
                    TextButton(onClick = { load(selectedSiteId) }) { Text("Refresh") }
                    TextButton(onClick = onLogout) { Text("Logout") }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEach { (tabId, label) ->
                    NavigationBarItem(
                        selected = activeTab == tabId,
                        onClick = { activeTab = tabId },
                        icon = { Text(label.take(2), fontWeight = FontWeight.Bold) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (loading && state.site == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.mustChangePassword) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        "Password masih default. Segera ganti password Anda.",
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF92400E),
                                    )
                                    TextButton(onClick = { showChangePasswordDialog = true }) { Text("Ganti") }
                                }
                            }
                        }
                    }

                    feedback?.let { msg ->
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Text(msg, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    when (activeTab) {
                        0 -> {
                            item {
                                Text("Ringkasan Operasional (${state.today})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    KpiTile(
                                        label = "Total Pegawai",
                                        value = state.kpis.totalEmployees.toString(),
                                        meta = "Terdaftar aktif",
                                        accent = Color(0xFF2563EB),
                                        modifier = Modifier.weight(1f).clickable { activeTab = 2 },
                                    )
                                    KpiTile(
                                        label = "Hadir Hari Ini",
                                        value = "${state.kpis.presentToday} (${state.kpis.onTimeRate}%)",
                                        meta = "Sudah check-in",
                                        accent = Color(0xFF10B981),
                                        modifier = Modifier.weight(1f).clickable { activeTab = 3 },
                                    )
                                }
                            }
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    KpiTile(
                                        label = "Terlambat",
                                        value = state.kpis.lateToday.toString(),
                                        meta = "Melewati jadwal",
                                        accent = Color(0xFFF59E0B),
                                        modifier = Modifier.weight(1f).clickable { activeTab = 3 },
                                    )
                                    KpiTile(
                                        label = "Belum Hadir",
                                        value = state.kpis.absentToday.toString(),
                                        meta = "Sakit/Izin/Alpa",
                                        accent = Color(0xFFEF4444),
                                        modifier = Modifier.weight(1f).clickable {
                                            if (tabs.any { it.first == 1 }) activeTab = 1
                                        },
                                    )
                                }
                            }
                            state.site?.let { site ->
                                item {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(site.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("Tenant: ${state.tenantName}", style = MaterialTheme.typography.bodySmall)
                                            Text("Timezone: ${site.timezone} • Radius: ${site.radiusMeters} m", style = MaterialTheme.typography.bodySmall)
                                            Text("Koordinat: ${site.latitude ?: "-"}, ${site.longitude ?: "-"}", style = MaterialTheme.typography.bodySmall)
                                            if (site.notes.isNotBlank()) {
                                                Text("Catatan: ${site.notes}", style = MaterialTheme.typography.bodySmall)
                                            }
                                            if (state.canManageSite) {
                                                Spacer(Modifier.height(4.dp))
                                                OutlinedButton(onClick = { showEditSiteDialog = true }) {
                                                    Text("Edit Site")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            if (state.policy.izinKehadiran) {
                                item {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("Informasi Kehadiran", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                KpiTile("Sakit", state.kpis.leaveSakit.toString(), "Hari ini", Color(0xFF3B82F6), Modifier.weight(1f))
                                                KpiTile("Izin", state.kpis.leaveIzin.toString(), "Hari ini", Color(0xFF10B981), Modifier.weight(1f))
                                                KpiTile("Pending", state.kpis.leavePending.toString(), "Menunggu", Color(0xFFF59E0B), Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                                if (state.absentEmployees.isNotEmpty()) {
                                    item {
                                        Text("Belum Check-in (${state.absentEmployees.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    items(state.absentEmployees) { abs ->
                                        Card(modifier = Modifier.fillMaxWidth()) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Text(abs.employee, fontWeight = FontWeight.Medium)
                                                Text(abs.note, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                            if (state.policy.izinOvertime) {
                                item {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("Izin Overtime & Report Overtime", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("Paket modul Overtime aktif sesuai Policy Dashboard Client.", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                            if (state.policy.editPolicy) {
                                item {
                                    Text("Employee Capability (Site Policy)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                items(state.capabilities, key = { it.key }) { cap ->
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(cap.label, fontWeight = FontWeight.Medium)
                                                Text(cap.domain, style = MaterialTheme.typography.bodySmall)
                                            }
                                            Switch(
                                                checked = capDraft[cap.key] ?: cap.enabled,
                                                enabled = state.canManagePolicies,
                                                onCheckedChange = { checked -> capDraft[cap.key] = checked },
                                            )
                                        }
                                    }
                                }
                                if (state.canManagePolicies) {
                                    item {
                                        Button(
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = {
                                                val siteId = state.site?.id ?: return@Button
                                                val creds = SecureSessionStore(context).load() ?: return@Button
                                                scope.launch {
                                                    val res = clientApi.saveCapabilities(
                                                        accessToken = creds.accessToken,
                                                        deviceSessionId = creds.deviceSessionId,
                                                        siteId = siteId,
                                                        effectiveFrom = state.today,
                                                        capabilities = capDraft.toMap(),
                                                        expectedRevision = state.capabilityRevision,
                                                    )
                                                    res.onSuccess { (msg, rev) ->
                                                        feedback = msg
                                                        state = state.copy(capabilityRevision = rev ?: state.capabilityRevision)
                                                    }.onFailure { err ->
                                                        feedback = err.message ?: "Gagal menyimpan Employee Capability."
                                                    }
                                                }
                                            },
                                        ) {
                                            Text("Simpan Employee Capability")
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
                                    Text("Daftar Pegawai (${state.employees.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    if (state.canAddEmployees) {
                                        Button(onClick = { showAddEmployeeDialog = true }) { Text("+ Tambah") }
                                    }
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
                            val filteredEmployees = state.employees.filter {
                                val q = employeeQuery.trim().lowercase()
                                q.isEmpty() || it.name.lowercase().contains(q) ||
                                    it.employeeNumber.lowercase().contains(q) ||
                                    it.email.lowercase().contains(q)
                            }
                            items(filteredEmployees, key = { "${it.id}-${it.email}" }) { emp ->
                                Card(modifier = Modifier.fillMaxWidth().clickable { selectedEmployee = emp }) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(emp.name, fontWeight = FontWeight.Bold)
                                        Text("${emp.employeeNumber} • ${emp.email}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        3 -> {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = !attendanceModeRange,
                                        onClick = { attendanceModeRange = false },
                                        label = { Text("Live Hari Ini") },
                                    )
                                    FilterChip(
                                        selected = attendanceModeRange,
                                        onClick = { attendanceModeRange = true },
                                        label = { Text("Rentang Tanggal") },
                                    )
                                }
                            }
                            if (!attendanceModeRange) {
                                item {
                                    Text("Report Kehadiran (${state.today})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                items(state.attendanceRecords) { rec ->
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(rec.employee, fontWeight = FontWeight.Bold)
                                            Text("Check-in/out: ${rec.checkIn} - ${rec.checkOut} • ${rec.method} (${rec.riskLevel})", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            } else {
                                item {
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(value = rangeFrom, onValueChange = { rangeFrom = it }, label = { Text("Dari (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                                            OutlinedTextField(value = rangeTo, onValueChange = { rangeTo = it }, label = { Text("Sampai (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                                            Button(
                                                modifier = Modifier.fillMaxWidth(),
                                                onClick = {
                                                    val siteId = state.site?.id ?: return@Button
                                                    val creds = SecureSessionStore(context).load() ?: return@Button
                                                    scope.launch {
                                                        rangeLoading = true
                                                        clientApi.fetchAttendanceRange(creds.accessToken, creds.deviceSessionId, siteId, rangeFrom.trim(), rangeTo.trim())
                                                            .onSuccess { rangeItems = it }
                                                            .onFailure { err -> feedback = err.message ?: "Gagal memuat rentang kehadiran." }
                                                        rangeLoading = false
                                                    }
                                                },
                                            ) { Text(if (rangeLoading) "Memuat..." else "Terapkan Filter") }
                                        }
                                    }
                                }
                                items(rangeItems) { item ->
                                    Card(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(item.employee, fontWeight = FontWeight.Bold)
                                            Text("${item.date} ${item.time} • ${item.action} • ${item.method} (${item.riskLevel})", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }

                        4 -> {
                            item {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Patroli", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (state.policy.guardTour) Text("Guard Tour Patrol aktif (preview).", style = MaterialTheme.typography.bodySmall)
                                        if (state.policy.patrolOps) Text("Patrol Ops aktif (preview).", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        5 -> {
                            item {
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Payroll (Mock)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("Tab Payroll aktif dalam mode mock/preview sesuai Policy Dashboard Client.", style = MaterialTheme.typography.bodySmall)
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
                        feedback = "Lengkapi nama, koordinat, dan radius site dengan benar."
                        return@Button
                    }
                    showEditSiteDialog = false
                    val creds = SecureSessionStore(context).load() ?: return@Button
                    scope.launch {
                        clientApi.updateSite(
                            creds.accessToken, creds.deviceSessionId, activeSite.id,
                            name.trim(), timezone.trim().ifBlank { "Asia/Jakarta" }, latNum, lonNum, radNum, notes.trim(),
                        ).onSuccess { msg ->
                            feedback = msg
                            load(activeSite.id)
                        }.onFailure { err -> feedback = err.message ?: "Gagal memperbarui site." }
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
                    val creds = SecureSessionStore(context).load() ?: return@Button
                    scope.launch {
                        clientApi.createEmployee(
                            creds.accessToken, creds.deviceSessionId, activeSite.id,
                            nip.trim(), name.trim(), email.trim(), hp.trim(), addr.trim(),
                            gender.trim(), marital.trim(), startDate.trim(), jobTitle.trim(),
                        ).onSuccess { msg ->
                            feedback = msg
                            load(activeSite.id)
                        }.onFailure { err -> feedback = err.message ?: "Gagal menambah pegawai." }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showAddEmployeeDialog = false }) { Text("Batal") } },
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
                    val creds = SecureSessionStore(context).load() ?: return@Button
                    scope.launch {
                        clientApi.changePassword(creds.accessToken, creds.deviceSessionId, curPw, newPw)
                            .onSuccess { msg ->
                                feedback = msg
                                state = state.copy(mustChangePassword = false)
                            }
                            .onFailure { err -> feedback = err.message ?: "Gagal mengganti password." }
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
            confirmButton = { TextButton(onClick = { selectedEmployee = null }) { Text("Tutup") } },
        )
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    meta: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accent, RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
            )
            Column(modifier = Modifier.padding(12.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text(meta, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
