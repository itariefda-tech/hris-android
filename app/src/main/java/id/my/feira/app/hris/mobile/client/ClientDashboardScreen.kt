package id.my.feira.app.hris.mobile.client

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import id.my.feira.app.hris.mobile.R
import id.my.feira.app.hris.mobile.attendance.AttendanceGlyph
import id.my.feira.app.hris.mobile.attendance.AttendanceIcon
import id.my.feira.app.hris.mobile.attendance.GuardTourCheckpoint
import id.my.feira.app.hris.mobile.attendance.GuardTourPatrolStage
import id.my.feira.app.hris.mobile.attendance.GuardTourSimTheme
import id.my.feira.app.hris.mobile.attendance.captureForegroundLocation
import id.my.feira.app.hris.mobile.attendance.hasPreciseLocation
import id.my.feira.app.hris.mobile.auth.BootstrapSnapshot
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import id.my.feira.app.hris.mobile.auth.decodeSampledBitmap
import id.my.feira.app.hris.mobile.ui.EmployeeV2Palette
import id.my.feira.app.hris.mobile.ui.HrisEmployeeV2Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    var approvalStage by remember { mutableStateOf("overtime") } // "overtime" | "timesheet" | "izin"
    var izinSubTab by remember { mutableStateOf("all") }
    var capabilityCardExpanded by remember { mutableStateOf(false) }
    var timesheetItems by remember(selectedSiteId) { mutableStateOf<List<ClientTimesheetItem>>(emptyList()) }
    var timesheetLoading by remember(selectedSiteId) { mutableStateOf(false) }
    var timesheetDecisionTarget by remember { mutableStateOf<Pair<ClientTimesheetItem, String>?>(null) }
    var timesheetDecisionNote by remember { mutableStateOf("") }
    var timesheetDecisionBusy by remember { mutableStateOf(false) }

    var lang by remember { mutableStateOf(ClientPrefs.getLanguage(context)) }
    var themeOverride by remember { mutableStateOf(ClientPrefs.getTheme(context)) }
    val isDark = (themeOverride ?: state.clientTheme).equals("dark", ignoreCase = true)
    val palette = remember(isDark) { clientPaletteFor(isDark) }
    val strings = remember(lang) { clientStringsFor(lang) }

    var picPhoto by remember(snapshot.accountReference) { mutableStateOf<ImageBitmap?>(null) }
    var picPhotoBusy by remember(snapshot.accountReference) { mutableStateOf(false) }
    var showPicPhotoDialog by remember { mutableStateOf(false) }
    var clockTimeText by remember { mutableStateOf(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))) }

    var csvExportMode by remember { mutableStateOf("all") }
    var csvMonthYear by remember { mutableIntStateOf(LocalDate.now().year) }
    var csvMonthNum by remember { mutableIntStateOf(LocalDate.now().monthValue) }
    var csvExporting by remember { mutableStateOf(false) }

    var patrolRouteId by remember(selectedSiteId) { mutableStateOf<Int?>(null) }
    var patrolDateStart by remember { mutableStateOf("") }
    var patrolDateEnd by remember { mutableStateOf("") }
    var patrolCategory by remember { mutableStateOf("all") }
    var patrolScope by remember { mutableStateOf("all") }
    var selectedPatrolEvent by remember { mutableStateOf<ClientPatrolOpsEvent?>(null) }
    var patrolExporting by remember { mutableStateOf(false) }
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

    var pendingGpsAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val gpsPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        val fineGranted = granted[Manifest.permission.ACCESS_FINE_LOCATION] == true || hasPreciseLocation(context)
        if (fineGranted) {
            pendingGpsAction?.invoke()
        } else {
            notify("Izinkan lokasi presisi (Precise GPS) untuk mengambil koordinat Site.", true)
        }
        pendingGpsAction = null
    }

    fun uploadPicPhotoBytes(photoBytes: ByteArray, fallbackBitmap: Bitmap) {
        scope.launch {
            picPhotoBusy = true
            val res = withContext(Dispatchers.IO) {
                runtime.auth.authorized(snapshot.accountReference) { session ->
                    runtime.api.updateProfilePhoto(session.accessToken, session.deviceSessionId, photoBytes)
                }
            }
            when (res) {
                is MobileResult.Success -> {
                    val bytes = res.value
                    picPhoto = bytes?.let { b ->
                        BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
                    } ?: fallbackBitmap.asImageBitmap()
                    showPicPhotoDialog = false
                    notify(if (lang == "en") "Profile photo updated." else "Foto profil berhasil diperbarui.")
                }
                is MobileResult.Failure -> notify(res.error.message, true)
            }
            picPhotoBusy = false
        }
    }

    val picCameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            uploadPicPhotoBytes(out.toByteArray(), bitmap)
        }
    }

    val picCameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            picCameraLauncher.launch(null)
        } else {
            notify("Izin kamera diperlukan untuk mengambil foto profil.", true)
        }
    }

    val picGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            val bitmap = decodeSampledBitmap(context, uri, 800, 800)
            if (bitmap != null) {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
                uploadPicPhotoBytes(out.toByteArray(), bitmap)
            } else {
                notify("Gagal membaca gambar dari perangkat.", true)
            }
        }
    }

    fun toggleThemeMode(nextDark: Boolean) {
        val nextTheme = if (nextDark) "dark" else "light"
        themeOverride = nextTheme
        ClientPrefs.setTheme(context, nextTheme)
        scope.launch {
            withContext(Dispatchers.IO) {
                runtime.auth.authorized(snapshot.accountReference) { session ->
                    clientApi.saveTheme(session.accessToken, session.deviceSessionId, nextTheme)
                }
            }
        }
    }

    fun toggleLanguage(nextLang: String) {
        lang = nextLang
        ClientPrefs.setLanguage(context, nextLang)
    }

    fun refreshPatrol(overrideRouteId: Int? = patrolRouteId) {
        val siteId = state.site?.id ?: return
        scope.launch {
            patrolLoading = true
            val res = withContext(Dispatchers.IO) {
                runtime.auth.authorized(snapshot.accountReference) { session ->
                    clientApi.fetchPatrolOverview(
                        accessToken = session.accessToken,
                        deviceSessionId = session.deviceSessionId,
                        siteId = siteId,
                        routeId = overrideRouteId,
                        dateStart = patrolDateStart,
                        dateEnd = patrolDateEnd,
                        category = patrolCategory,
                        scope = patrolScope,
                    )
                }
            }
            when (res) {
                is MobileResult.Success -> patrolOverview = res.value
                is MobileResult.Failure -> notify(res.error.message, true)
            }
            patrolLoading = false
        }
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

    LaunchedEffect(snapshot.accountReference) {
        picPhotoBusy = true
        val res = withContext(Dispatchers.IO) {
            runtime.auth.authorized(snapshot.accountReference) { session ->
                runtime.api.getProfilePhoto(session.accessToken, session.deviceSessionId)
            }
        }
        if (res is MobileResult.Success && res.value != null) {
            val bytes = res.value
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth in 1..1024 && bounds.outHeight in 1..1024) {
                picPhoto = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }
        }
        picPhotoBusy = false
    }

    LaunchedEffect(Unit) {
        while (true) {
            clockTimeText = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            delay(15_000L)
        }
    }

    val tabs = remember(state.policy, strings) {
        buildList {
            add(0 to strings.navHome)
            if (state.policy.izinOvertime || state.policy.izinKehadiran || state.policy.timesheetReview) {
                add(1 to strings.navApproval)
            }
            add(2 to strings.navEmployees)
            add(3 to strings.navReports)
            if (state.policy.guardTour || state.policy.patrolOps) {
                add(4 to strings.navPatrol)
            }
            if (state.policy.payroll) {
                add(5 to strings.navPayroll)
            }
            add(6 to strings.navSettings)
        }
    }

    val isClientAdmin = snapshot.roles.contains("client_admin")

    HrisEmployeeV2Theme {
        CompositionLocalProvider(LocalClientPalette provides palette) {
            val activeColorScheme = if (isDark) {
                darkColorScheme(
                    primary = palette.teal,
                    onPrimary = Color.White,
                    secondary = palette.blue,
                    surface = palette.surface,
                    onSurface = palette.ink,
                    surfaceVariant = palette.surfaceAlt,
                    onSurfaceVariant = palette.muted,
                    background = palette.background,
                    onBackground = palette.ink,
                    outline = palette.border,
                    outlineVariant = palette.border,
                    error = palette.red,
                )
            } else {
                MaterialTheme.colorScheme
            }
            MaterialTheme(colorScheme = activeColorScheme) {
                Scaffold(
                    containerColor = palette.background,
                    bottomBar = {
                        NavigationBar(containerColor = palette.navContainer, tonalElevation = 4.dp) {
                            tabs.forEach { (tabId, label) ->
                                val selected = activeTab == tabId
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tabId },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (tabId == 1 && state.kpis.overtimePending > 0) {
                                                    Badge(
                                                        containerColor = palette.red,
                                                        contentColor = Color.White,
                                                    ) {
                                                        Text(
                                                            if (state.kpis.overtimePending > 99) "99+" else state.kpis.overtimePending.toString(),
                                                            fontSize = 9.sp,
                                                        )
                                                    }
                                                }
                                            },
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(if (selected) palette.teal else palette.chipBg)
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
                                                    tint = if (selected) Color.White else palette.ink,
                                                )
                                            }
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
                                        selectedTextColor = palette.ink,
                                        unselectedTextColor = palette.muted,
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
                                color = palette.surface,
                                border = BorderStroke(1.dp, palette.border),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            if (isDark) Brush.linearGradient(listOf(palette.surface, palette.surfaceAlt))
                                            else Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFF5D6))),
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
                                            modifier = Modifier.size(36.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                                            Text(
                                                state.tenantName,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.5.sp,
                                                color = palette.ink,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                "HRIS MOBILE CLIENT",
                                                fontSize = 9.5.sp,
                                                letterSpacing = 1.4.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.teal,
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = palette.chipBg,
                                                border = BorderStroke(1.dp, palette.border),
                                                modifier = Modifier.clickable { toggleLanguage(if (lang == "id") "en" else "id") },
                                            ) {
                                                Text(
                                                    lang.uppercase(),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = palette.ink,
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = palette.chipBg,
                                                border = BorderStroke(1.dp, palette.border),
                                                modifier = Modifier.clickable { toggleThemeMode(!isDark) },
                                            ) {
                                                Text(
                                                    if (isDark) "☀" else "☾",
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = palette.ink,
                                                )
                                            }
                                            SmallHeaderIconPill(AttendanceGlyph.Refresh, "Sinkronkan") { load(selectedSiteId) }
                                            SmallHeaderIconPill(AttendanceGlyph.Exit, "Keluar", isDanger = true, onClick = onLogout)
                                        }
                                    }
                                }
                            }
                        }

                        // 2. Navy-to-Teal Executive Hero & Client PIC Identity Card
                        item {
                            val picName = state.clientPic?.name?.ifBlank { snapshot.displayName } ?: snapshot.displayName
                            val picTitle = state.clientPic?.title?.ifBlank { "Client PIC" } ?: "Client PIC"
                            val picInitials = picName.split(" ").filter { it.isNotBlank() }.take(2)
                                .joinToString("") { it.first().uppercaseChar().toString() }.ifBlank { "PC" }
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
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            ClientPicAvatar(
                                                photo = picPhoto,
                                                busy = picPhotoBusy,
                                                initials = picInitials,
                                                sizeDp = 50,
                                                onClick = { showPicPhotoDialog = true },
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    state.clientName,
                                                    color = Color(0xFF93C5FD),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    picName,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 16.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    picTitle,
                                                    color = Color(0xFFCBD5E1),
                                                    fontSize = 11.5.sp,
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = Color.White.copy(alpha = 0.16f),
                                                ) {
                                                    Text(
                                                        "$clockTimeText • ${state.today.ifBlank { "-" }}",
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.5.sp,
                                                    )
                                                }
                                                if (tabs.any { it.first == 1 }) {
                                                    BadgedBox(
                                                        badge = {
                                                            if (state.kpis.overtimePending > 0) {
                                                                Badge(containerColor = Color(0xFFEF4444), contentColor = Color.White) {
                                                                    Text(state.kpis.overtimePending.toString(), fontSize = 8.5.sp)
                                                                }
                                                            }
                                                        },
                                                    ) {
                                                        Surface(
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = Color.White.copy(alpha = 0.16f),
                                                            modifier = Modifier.clickable { activeTab = 1 },
                                                        ) {
                                                            Box(Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                                                                AttendanceIcon(AttendanceGlyph.Bell, Modifier.size(15.dp), Color.White)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        val contactItems = listOfNotNull(
                                            state.clientPic?.email?.takeIf { it.isNotBlank() },
                                            state.clientPic?.phone?.takeIf { it.isNotBlank() },
                                        )
                                        if (contactItems.isNotEmpty()) {
                                            Text(
                                                contactItems.joinToString("  •  "),
                                                color = Color(0xFFE2E8F0),
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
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
                                SectionHeader(strings.overviewTitle, "${strings.overviewSubtitle} • ${state.site?.name ?: "-"}")
                            }
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ClientKpiCard(
                                        label = if (lang == "en") "TOTAL STAFF" else "TOTAL PEGAWAI",
                                        value = state.kpis.totalEmployees.toString(),
                                        meta = if (lang == "en") "Active assignment" else "Assignment aktif",
                                        accent = palette.blue,
                                        modifier = Modifier.weight(1f).clickable { activeTab = 2 },
                                    )
                                    ClientKpiCard(
                                        label = if (lang == "en") "PRESENT TODAY" else "HADIR HARI INI",
                                        value = "${state.kpis.presentToday} (${state.kpis.onTimeRate}%)",
                                        meta = if (lang == "en") "Checked in" else "Sudah check-in",
                                        accent = palette.green,
                                        modifier = Modifier.weight(1f).clickable { activeTab = 3 },
                                    )
                                }
                            }
                            item {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ClientKpiCard(
                                        label = if (lang == "en") "LATE" else "TERLAMBAT",
                                        value = state.kpis.lateToday.toString(),
                                        meta = if (lang == "en") "Past shift grace" else "Melewati batas",
                                        accent = palette.amber,
                                        modifier = Modifier.weight(1f).clickable { activeTab = 3 },
                                    )
                                    ClientKpiCard(
                                        label = if (lang == "en") "ABSENT" else "BELUM HADIR",
                                        value = state.kpis.absentToday.toString(),
                                        meta = if (lang == "en") "Sick / Leave / Missing" else "Sakit / Izin / Alpa",
                                        accent = palette.red,
                                        modifier = Modifier.weight(1f).clickable {
                                            if (tabs.any { it.first == 1 }) activeTab = 1
                                        },
                                    )
                                }
                            }
                            item {
                                ClientAttendanceRingCard(
                                    present = state.kpis.presentToday,
                                    total = state.kpis.totalEmployees,
                                    rate = state.kpis.onTimeRate,
                                    leaveIzin = state.kpis.leaveIzin,
                                    leaveSakit = state.kpis.leaveSakit,
                                    leavePending = state.kpis.leavePending,
                                    strings = strings,
                                    lang = lang,
                                    palette = palette,
                                    onViewDetail = { activeTab = 3 },
                                )
                            }
                            item {
                                ClientCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(strings.recentCheckinsTitle, fontWeight = FontWeight.Bold, color = palette.ink)
                                        Text(
                                            "${strings.viewAll} →",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.teal,
                                            modifier = Modifier.clickable { activeTab = 3 },
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    if (state.attendanceRecords.isEmpty()) {
                                        Text(strings.noCheckinsToday, fontSize = 12.sp, color = palette.muted)
                                    } else {
                                        state.attendanceRecords.take(5).forEachIndexed { idx, rec ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = palette.chipBg,
                                                        modifier = Modifier.size(30.dp),
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(
                                                                rec.employee.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 12.sp,
                                                                color = palette.ink,
                                                            )
                                                        }
                                                    }
                                                    Column {
                                                        Text(rec.employee, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = palette.ink)
                                                        Text("${rec.checkIn} - ${rec.checkOut}", fontSize = 11.sp, color = palette.muted)
                                                    }
                                                }
                                                StatusTag(
                                                    "${rec.method.uppercase()} (${rec.riskScore})",
                                                    rec.riskLevel.equals("low", true),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                ClientCard {
                                    Text(strings.quickActionsTitle, fontWeight = FontWeight.Bold, color = palette.ink)
                                    Spacer(Modifier.height(8.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f),
                                            onClick = { activeTab = 2 },
                                        ) { Text(strings.navEmployees, fontSize = 12.sp) }
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f),
                                            onClick = { activeTab = 3 },
                                        ) { Text(strings.navReports, fontSize = 12.sp) }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (tabs.any { it.first == 1 }) {
                                            Button(
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.buttonColors(containerColor = palette.teal),
                                                onClick = { activeTab = 1 },
                                            ) {
                                                Text(
                                                    if (state.kpis.overtimePending > 0) "${strings.navApproval} (${state.kpis.overtimePending})"
                                                    else strings.navApproval,
                                                    fontSize = 12.sp,
                                                )
                                            }
                                        }
                                        OutlinedButton(
                                            modifier = Modifier.weight(1f),
                                            onClick = { activeTab = 6 },
                                        ) { Text(strings.navSettings, fontSize = 12.sp) }
                                    }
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
                                                Text("Profil & Geofence Site", fontWeight = FontWeight.Bold, color = palette.ink)
                                                Text(site.name, fontSize = 13.sp, color = palette.teal, fontWeight = FontWeight.SemiBold)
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
                            if (state.policy.commercialHub && (state.contract != null || state.billingSummary != null)) {
                                item {
                                    ClientCard {
                                        Text("Kontrak, SLA & Estimasi Tagihan", fontWeight = FontWeight.Bold, color = palette.ink)
                                        Spacer(Modifier.height(6.dp))
                                        state.contract?.let { c ->
                                            InfoRow("No. Kontrak", c.contractNo)
                                            InfoRow("Periode", "${c.startDate} s/d ${c.endDate} (Notice ${c.noticePeriodDays}h)")
                                            if (c.slaSummary.isNotBlank()) InfoRow("SLA", c.slaSummary)
                                        }
                                        state.billingSummary?.let { b ->
                                            InfoRow(
                                                "Estimasi Pro-Forma",
                                                "Rp ${String.format(Locale("id", "ID"), "%,.0f", b.calculatedAmount)} (${b.unitCount} unit)",
                                            )
                                        }
                                    }
                                }
                            }
                            if (state.policy.multisiteRollup && state.siteRollup.size > 1) {
                                item {
                                    ClientCard {
                                        Text("Ringkasan Lintas Site (${state.siteRollup.size} site)", fontWeight = FontWeight.Bold, color = palette.ink)
                                        Spacer(Modifier.height(6.dp))
                                        state.siteRollup.forEach { sr ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable(enabled = !sr.isCurrent) {
                                                        selectedSiteId = sr.id
                                                        load(sr.id)
                                                    }
                                                    .padding(vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(sr.name, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = palette.ink)
                                                    Text(
                                                        "Hadir ${sr.presentToday}/${sr.totalEmployees} (${sr.attendanceRate}%) · Telat ${sr.lateToday} · Absen ${sr.absentToday}",
                                                        fontSize = 11.sp,
                                                        color = palette.muted,
                                                    )
                                                }
                                                StatusTag(if (sr.isCurrent) "Aktif" else "Buka", sr.isCurrent)
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                ClientCard {
                                    Text("Fasilitas Portal Aktif", fontWeight = FontWeight.Bold, color = palette.ink)
                                    Spacer(Modifier.height(8.dp))
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusTag("Edit Site", state.policy.editSite)
                                        StatusTag("Tambah Pegawai", state.policy.tambahPegawai)
                                        StatusTag("Employee Capability", state.policy.editPolicy)
                                        StatusTag("Info Hadir", state.policy.izinKehadiran)
                                        StatusTag("Overtime", state.policy.izinOvertime)
                                        StatusTag("Timesheet", state.policy.timesheetReview)
                                        StatusTag("Report Hadir", true)
                                        StatusTag("Multi-Site", state.policy.multisiteRollup)
                                        StatusTag("Roster", state.policy.rosterCoverage)
                                        StatusTag("Forensik", state.policy.attendanceForensics)
                                        StatusTag("Kontrak/Billing", state.policy.commercialHub)
                                        StatusTag("Scorecard", state.policy.executiveScorecard)
                                        StatusTag("Patrol Ops", state.policy.patrolOps)
                                        StatusTag("Guard Tour", state.policy.guardTour)
                                        StatusTag("Audit Log", state.policy.auditLog)
                                        StatusTag("Tambah User", state.policy.manageClientUsers)
                                        StatusTag("Payroll", state.policy.payroll)
                                    }
                                }
                            }
                        }

                        1 -> {
                            item {
                                SectionHeader("Approval Client", "Persetujuan overtime & fasilitas izin")
                            }
                            // Main stage toggle buttons (Overtime, Timesheet, Izin)
                            item {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    buildList {
                                        add("overtime" to if (state.kpis.overtimePending > 0) "Overtime (${state.kpis.overtimePending})" else "Overtime")
                                        if (state.policy.timesheetReview) add("timesheet" to "Timesheet")
                                        if (state.policy.izinKehadiran) add("izin" to "Izin (${state.siteLeaves.size})")
                                    }.forEach { (key, label) ->
                                        val active = approvalStage == key
                                        Surface(
                                            onClick = { approvalStage = key },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (active) palette.teal else palette.surface,
                                            border = BorderStroke(1.dp, if (active) palette.teal else palette.border),
                                            modifier = Modifier.weight(1f),
                                        ) {
                                            Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                                                Text(
                                                    label,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = if (active) Color.White else palette.ink,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (approvalStage == "overtime") {
                                if (state.policy.izinOvertime) {
                                    item {
                                        ClientCard {
                                            val appHrs = String.format(Locale.US, "%.1f", state.overtimeMonthSummary.approvedMinutes / 60.0)
                                            val pendHrs = String.format(Locale.US, "%.1f", state.overtimeMonthSummary.pendingMinutes / 60.0)
                                            Text("Tracker Lembur Bulan Berjalan", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.ink)
                                            Text(
                                                "Disetujui: $appHrs jam (${state.overtimeMonthSummary.approvedCount} req) • Menunggu: $pendHrs jam (${state.overtimeMonthSummary.pendingCount} req)",
                                                fontSize = 11.5.sp,
                                                color = palette.muted,
                                            )
                                        }
                                    }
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
                                            Text("Approval Overtime Nonaktif", fontWeight = FontWeight.Bold, color = palette.ink)
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "Fitur approval Overtime belum diaktifkan pada Policy Dashboard Client untuk client ini.",
                                                fontSize = 12.sp,
                                                color = palette.muted,
                                            )
                                        }
                                    }
                                }
                            } else if (approvalStage == "timesheet") {
                                val currentSiteId = state.site?.id ?: 0
                                item {
                                    LaunchedEffect(approvalStage, currentSiteId) {
                                        if (currentSiteId > 0 && !timesheetLoading) {
                                            timesheetLoading = true
                                            val res = withContext(Dispatchers.IO) {
                                                runtime.auth.authorized(snapshot.accountReference) { session ->
                                                    clientApi.fetchTimesheets(session.accessToken, session.deviceSessionId, currentSiteId)
                                                }
                                            }
                                            if (res is MobileResult.Success) timesheetItems = res.value
                                            timesheetLoading = false
                                        }
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("Review Timesheet Periode", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.ink)
                                        OutlinedButton(
                                            enabled = !timesheetLoading && currentSiteId > 0,
                                            onClick = {
                                                scope.launch {
                                                    timesheetLoading = true
                                                    val res = withContext(Dispatchers.IO) {
                                                        runtime.auth.authorized(snapshot.accountReference) { session ->
                                                            clientApi.fetchTimesheets(session.accessToken, session.deviceSessionId, currentSiteId)
                                                        }
                                                    }
                                                    when (res) {
                                                        is MobileResult.Success -> timesheetItems = res.value
                                                        is MobileResult.Failure -> notify(res.error.message, true)
                                                    }
                                                    timesheetLoading = false
                                                }
                                            },
                                        ) { Text(if (timesheetLoading) "..." else "Refresh", fontSize = 11.5.sp) }
                                    }
                                }
                                if (timesheetItems.isEmpty()) {
                                    item {
                                        ClientCard {
                                            Text(if (timesheetLoading) "Memuat timesheet..." else "Belum ada timesheet untuk site ini.", fontSize = 12.sp, color = palette.muted)
                                        }
                                    }
                                } else {
                                    items(timesheetItems, key = { "ts-${it.id}" }) { ts ->
                                        ClientCard {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f)) {
                                                    Text(ts.employeeName, fontWeight = FontWeight.Bold, color = palette.ink)
                                                    Text("${ts.periodStart} s/d ${ts.periodEnd} • ${ts.presentDays} hari (${String.format(Locale.US, "%.1f", ts.netWorkMinutes / 60.0)} jam)", fontSize = 11.5.sp, color = palette.muted)
                                                }
                                                StatusTag(ts.status.uppercase(), ts.status.equals("approved", true))
                                            }
                                            if (ts.approvalRoutingActive) {
                                                Text("Diproses melalui Approval Routing", fontSize = 11.sp, color = palette.muted)
                                            } else if (ts.canApprove || ts.canReject) {
                                                Spacer(Modifier.height(6.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    if (ts.canApprove) {
                                                        Button(
                                                            onClick = { timesheetDecisionTarget = ts to "approve"; timesheetDecisionNote = "" },
                                                            colors = ButtonDefaults.buttonColors(containerColor = palette.teal),
                                                        ) { Text("Approve", fontSize = 12.sp) }
                                                    }
                                                    if (ts.canReject) {
                                                        OutlinedButton(
                                                            onClick = { timesheetDecisionTarget = ts to "reject"; timesheetDecisionNote = "" },
                                                        ) { Text("Reject", fontSize = 12.sp) }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                item {
                                    ClientCard {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("Daftar Izin, Sakit & Cuti", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.ink)
                                                StatusTag("${state.siteLeaves.size} pengajuan", true)
                                            }
                                            if (state.siteLeaves.isEmpty()) {
                                                Text("Belum ada pengajuan izin/sakit/cuti pada site ini.", fontSize = 12.sp, color = palette.muted)
                                            } else {
                                                state.siteLeaves.take(20).forEach { lv ->
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = palette.surfaceAlt,
                                                        border = BorderStroke(1.dp, palette.border),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    ) {
                                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                                Text(lv.employeeName, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = palette.ink)
                                                                StatusTag(lv.status.uppercase(), lv.status.equals("approved", true))
                                                            }
                                                            Text("${lv.leaveType.uppercase()} • ${lv.dateFrom} s/d ${lv.dateTo}", fontSize = 11.sp, color = palette.muted)
                                                            if (lv.reason.isNotBlank()) Text(lv.reason, fontSize = 11.5.sp, color = palette.ink)
                                                        }
                                                    }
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
                                            Text(emp.name, fontWeight = FontWeight.Bold, color = palette.ink)
                                            Text("${emp.employeeNumber} • ${emp.email}", fontSize = 12.sp, color = palette.muted)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusTag(if (emp.isActive) "Aktif" else "Nonaktif", emp.isActive)
                                            if (state.canAddEmployees) {
                                                OutlinedButton(
                                                    onClick = { editingEmployee = emp },
                                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                ) {
                                                    Text("Edit", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            item {
                                SectionHeader(strings.reportsTitle, strings.reportsSubtitle)
                            }
                            if (state.policy.izinKehadiran) {
                                item {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        ClientKpiCard("SAKIT", state.kpis.leaveSakit.toString(), "Hari ini", palette.blue, Modifier.weight(1f))
                                        ClientKpiCard("IZIN", state.kpis.leaveIzin.toString(), "Hari ini", palette.green, Modifier.weight(1f))
                                        ClientKpiCard("PENDING", state.kpis.leavePending.toString(), "Approval", palette.amber, Modifier.weight(1f))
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
                                        item { ClientCard { Text("Belum ada check-in hari ini.", color = palette.muted) } }
                                    } else {
                                        items(state.attendanceRecords) { rec ->
                                            ClientCard {
                                                Text(rec.employee, fontWeight = FontWeight.Bold, color = palette.ink)
                                                Text(
                                                    "In/Out: ${rec.checkIn} - ${rec.checkOut} • ${rec.method.uppercase()} (${rec.riskLevel} · ${rec.riskScore})",
                                                    fontSize = 12.sp,
                                                    color = palette.muted,
                                                )
                                                if (state.policy.attendanceForensics && rec.forensicSummary.isNotBlank()) {
                                                    Text(rec.forensicSummary, fontSize = 11.sp, color = palette.teal)
                                                }
                                            }
                                        }
                                    }
                                }
                                1 -> {
                                    if (state.absentEmployees.isEmpty()) {
                                        item { ClientCard { Text("Semua pegawai aktif sudah check-in.", color = palette.muted) } }
                                    } else {
                                        items(state.absentEmployees) { abs ->
                                            ClientCard {
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(abs.employee, fontWeight = FontWeight.Bold, color = palette.ink)
                                                    Text(abs.note, fontSize = 12.sp, color = palette.red)
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    item {
                                        ClientCard {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                ClientDatePickerField(
                                                    label = "Dari",
                                                    value = rangeFrom,
                                                    modifier = Modifier.weight(1f),
                                                    onPick = { showIsoDatePicker(context, rangeFrom) { rangeFrom = it } },
                                                )
                                                ClientDatePickerField(
                                                    label = "Sampai",
                                                    value = rangeTo,
                                                    modifier = Modifier.weight(1f),
                                                    onPick = { showIsoDatePicker(context, rangeTo) { rangeTo = it } },
                                                )
                                            }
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
                                            Text(item.employee, fontWeight = FontWeight.Bold, color = palette.ink)
                                            Text("${item.date} ${item.time} • ${item.action} • ${item.method} (${item.riskLevel} · ${item.riskScore})", fontSize = 12.sp, color = palette.muted)
                                        }
                                    }
                                }
                            }
                            item {
                                ClientCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(strings.exportCsvTitle, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = palette.ink)
                                        Text(
                                            if (lang == "en") "Download and share attendance logs for audit or reconciliation." else "Unduh data presensi lengkap untuk audit atau rekonsiliasi.",
                                            fontSize = 11.5.sp,
                                            color = palette.muted,
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilterChip(selected = csvExportMode == "all", onClick = { csvExportMode = "all" }, label = { Text("Semua") })
                                            FilterChip(selected = csvExportMode == "range", onClick = { csvExportMode = "range" }, label = { Text("Rentang") })
                                            FilterChip(selected = csvExportMode == "month", onClick = { csvExportMode = "month" }, label = { Text("Per Bulan") })
                                        }
                                        if (csvExportMode == "range") {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                ClientDatePickerField(
                                                    label = "Dari",
                                                    value = rangeFrom,
                                                    modifier = Modifier.weight(1f),
                                                    onPick = { showIsoDatePicker(context, rangeFrom) { rangeFrom = it } },
                                                )
                                                ClientDatePickerField(
                                                    label = "Sampai",
                                                    value = rangeTo,
                                                    modifier = Modifier.weight(1f),
                                                    onPick = { showIsoDatePicker(context, rangeTo) { rangeTo = it } },
                                                )
                                            }
                                        } else if (csvExportMode == "month") {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text("Bulan:", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.ink)
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    OutlinedButton(onClick = { csvMonthYear -= 1 }) { Text("−", fontSize = 13.sp) }
                                                    Text("$csvMonthYear", fontWeight = FontWeight.Bold, color = palette.ink)
                                                    OutlinedButton(onClick = { csvMonthYear += 1 }) { Text("+", fontSize = 13.sp) }
                                                }
                                            }
                                            Row(
                                                Modifier.horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                val months = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
                                                months.forEachIndexed { idx, mName ->
                                                    val mVal = idx + 1
                                                    FilterChip(
                                                        selected = csvMonthNum == mVal,
                                                        onClick = { csvMonthNum = mVal },
                                                        label = { Text(mName, fontSize = 11.sp) },
                                                    )
                                                }
                                            }
                                        }
                                        Button(
                                            enabled = !csvExporting && state.site != null,
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(containerColor = palette.teal),
                                            onClick = {
                                                val siteId = state.site?.id ?: return@Button
                                                val monthStr = String.format(Locale.US, "%04d-%02d", csvMonthYear, csvMonthNum)
                                                scope.launch {
                                                    csvExporting = true
                                                    val res = withContext(Dispatchers.IO) {
                                                        runtime.auth.authorized(snapshot.accountReference) { session ->
                                                            clientApi.downloadAttendanceCsv(
                                                                accessToken = session.accessToken,
                                                                deviceSessionId = session.deviceSessionId,
                                                                siteId = siteId,
                                                                mode = csvExportMode,
                                                                fromDate = rangeFrom.trim(),
                                                                toDate = rangeTo.trim(),
                                                                month = monthStr,
                                                            )
                                                        }
                                                    }
                                                    csvExporting = false
                                                    when (res) {
                                                        is MobileResult.Success -> {
                                                            val (fname, bytes) = res.value
                                                            runCatching {
                                                                shareExportedBytes(context, fname, bytes, "text/csv", strings.exportCsvTitle)
                                                            }.onFailure { err ->
                                                                notify(err.message ?: "Gagal membuka chooser CSV.", true)
                                                            }
                                                        }
                                                        is MobileResult.Failure -> notify(res.error.message, true)
                                                    }
                                                }
                                            },
                                        ) {
                                            Text(if (csvExporting) "Mengunduh..." else strings.downloadShareCsv)
                                        }
                                    }
                                }
                            }
                            if (state.policy.rosterCoverage) {
                                item {
                                    ClientCard {
                                        Text("Roster & Penggantian Hari Ini (${state.siteRosterToday.size})", fontWeight = FontWeight.Bold, color = palette.ink)
                                        Spacer(Modifier.height(6.dp))
                                        if (state.siteRosterToday.isEmpty()) {
                                            Text("Belum ada roster terjadwal hari ini.", fontSize = 12.sp, color = palette.muted)
                                        } else {
                                            state.siteRosterToday.take(20).forEach { r ->
                                                InfoRow(r.employeeName, "${r.shiftName} (${r.startTime}-${r.endTime}) · ${r.workMode}")
                                            }
                                        }
                                        if (state.siteCoverageToday.isNotEmpty()) {
                                            Spacer(Modifier.height(8.dp))
                                            Text("Penggantian Tugas (${state.siteCoverageToday.size})", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = palette.ink)
                                            state.siteCoverageToday.forEach { c ->
                                                InfoRow("${c.absentName} → ${c.replacementName}", c.status)
                                            }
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
                                        refreshPatrol(patrolRouteId)
                                    }
                                }
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    SectionHeader(strings.patrolTitle, strings.patrolSubtitle)
                                    OutlinedButton(
                                        enabled = !patrolLoading && currentSiteId > 0,
                                        onClick = { refreshPatrol(patrolRouteId) },
                                    ) { Text(if (patrolLoading) "..." else "Refresh", fontSize = 11.5.sp) }
                                }
                            }
                            if (patrolLoading && patrolOverview == null) {
                                item {
                                    Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = palette.ink)
                                    }
                                }
                            }
                            val po = patrolOverview
                            if (state.policy.guardTour && po != null) {
                                item {
                                    ClientCard {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Row(
                                                Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    Text("Guard Tour", fontWeight = FontWeight.Bold, color = palette.ink)
                                                    Text(
                                                        "Rute: ${po.routeName ?: "Default Site"} • ${po.checkpointsCount}${if (po.checkpointLimit > 0) "/${po.checkpointLimit}" else ""} titik • ${po.scansToday} scan",
                                                        fontSize = 12.sp,
                                                        color = palette.teal,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                                if (po.routeId != null && po.checkpoints.isNotEmpty()) {
                                                    OutlinedButton(
                                                        enabled = !patrolExporting,
                                                        onClick = {
                                                            val rId = po.routeId ?: return@OutlinedButton
                                                            scope.launch {
                                                                patrolExporting = true
                                                                val res = withContext(Dispatchers.IO) {
                                                                    runtime.auth.authorized(snapshot.accountReference) { session ->
                                                                        clientApi.downloadPatrolQrPdf(session.accessToken, session.deviceSessionId, currentSiteId, rId)
                                                                    }
                                                                }
                                                                patrolExporting = false
                                                                when (res) {
                                                                    is MobileResult.Success -> {
                                                                        val (fname, bytes) = res.value
                                                                        runCatching {
                                                                            shareExportedBytes(context, fname, bytes, "application/pdf", "Guard Tour QR PDF")
                                                                        }.onFailure { err ->
                                                                            notify(err.message ?: "Gagal membuka PDF.", true)
                                                                        }
                                                                    }
                                                                    is MobileResult.Failure -> notify(res.error.message, true)
                                                                }
                                                            }
                                                        },
                                                    ) { Text("QR PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                                                }
                                            }
                                            if (po.routes.size > 1) {
                                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    po.routes.forEach { r ->
                                                        FilterChip(
                                                            selected = (patrolRouteId ?: po.routeId) == r.id,
                                                            onClick = {
                                                                patrolRouteId = r.id
                                                                refreshPatrol(r.id)
                                                            },
                                                            label = { Text("${r.name} (${r.checkpointCount})", fontSize = 11.sp) },
                                                        )
                                                    }
                                                }
                                            }
                                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                StatusTag("Scan: ${po.scanMode.uppercase()}", true)
                                                StatusTag("GPS Wajib", po.requireGps)
                                                StatusTag("Selfie Wajib", po.requireSelfie)
                                                StatusTag("Strict", po.strictMode)
                                                StatusTag("${po.roundsPerShift} Ronde/Shift", true)
                                            }
                                            GuardTourPatrolStage(
                                                checkpoints = po.checkpoints.map { cp ->
                                                    GuardTourCheckpoint(
                                                        id = cp.id.toLong(),
                                                        sequenceNo = cp.sequenceOrder,
                                                        name = cp.name,
                                                        status = cp.status,
                                                        radiusMeters = cp.radiusMeters ?: 15,
                                                        latitude = cp.latitude,
                                                        longitude = cp.longitude,
                                                        markerType = cp.scanMode,
                                                        markerValue = cp.markerValue,
                                                        markerReady = cp.markerValue.isNotBlank(),
                                                    )
                                                },
                                                siteName = state.site?.name.orEmpty(),
                                                routeName = po.routeName.orEmpty(),
                                                scanMode = po.scanMode,
                                                requireGps = po.requireGps,
                                                requireSelfie = po.requireSelfie,
                                                strictMode = po.strictMode,
                                                siteLatitude = state.site?.latitude,
                                                siteLongitude = state.site?.longitude,
                                                officerNames = po.monitoringRows.map { it.employeeName },
                                                theme = GuardTourSimTheme(
                                                    cardBg = palette.surface,
                                                    surfaceMuted = palette.surfaceAlt,
                                                    border = palette.border,
                                                    ink = palette.ink,
                                                    muted = palette.muted,
                                                    accent = palette.navy,
                                                    accentText = Color.White,
                                                    warnText = palette.amber,
                                                ),
                                                testScanLabel = "Uji Simulasi Scan Checkpoint",
                                            )
                                            if (po.checkpoints.isEmpty()) {
                                                Text("Belum ada checkpoint Guard Tour pada rute ini.", fontSize = 12.sp, color = palette.muted)
                                            } else {
                                                po.checkpoints.forEach { cp ->
                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = palette.surfaceAlt,
                                                        border = BorderStroke(1.dp, palette.border),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    ) {
                                                        Row(
                                                            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Column(Modifier.weight(1f)) {
                                                                Text("${cp.sequenceOrder}. ${cp.name}", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = palette.ink)
                                                                val metaParts = listOfNotNull(
                                                                    cp.markerValue.takeIf { it.isNotBlank() }?.let { "${cp.scanMode.uppercase()}: $it" },
                                                                    cp.radiusMeters?.let { "Radius ${it}m" },
                                                                )
                                                                if (metaParts.isNotEmpty()) {
                                                                    Text(metaParts.joinToString(" · "), fontSize = 10.5.sp, color = palette.muted)
                                                                }
                                                            }
                                                            StatusTag(cp.status.uppercase(), cp.status.equals("scanned", true) || cp.status.equals("ready", true))
                                                        }
                                                    }
                                                }
                                            }
                                            if (po.monitoringRows.isNotEmpty()) {
                                                Text("Monitoring Tur Hari Ini", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = palette.ink)
                                                po.monitoringRows.forEach { mon ->
                                                    Row(
                                                        Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Column(Modifier.weight(1f)) {
                                                            Text(mon.employeeName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.ink)
                                                            Text("${mon.completedCheckpoints}/${mon.totalCheckpoints} checkpoint", fontSize = 11.sp, color = palette.muted)
                                                        }
                                                        StatusTag(mon.statusLabel, mon.status.equals("completed", true) || mon.status.equals("ongoing", true))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (state.policy.patrolOps && po != null) {
                                item {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ClientKpiCard("TOTAL", po.totalEvents.toString(), "Log", palette.blue, Modifier.weight(1f))
                                        ClientKpiCard("OPEN", po.openEvents.toString(), "Aktif", palette.amber, Modifier.weight(1f))
                                        ClientKpiCard("CRITICAL", po.criticalEvents.toString(), "Eskalasi", palette.red, Modifier.weight(1f))
                                        ClientKpiCard("SLA TELAT", po.lateSlaCount.toString(), "Overdue", palette.red, Modifier.weight(1f))
                                    }
                                }
                                item {
                                    ClientCard {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text("Filter & Export Patroli Ops", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = palette.ink)
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                ClientDatePickerField(
                                                    label = "Dari",
                                                    value = patrolDateStart,
                                                    placeholder = "Semua tanggal",
                                                    modifier = Modifier.weight(1f),
                                                    onPick = { showIsoDatePicker(context, patrolDateStart.ifBlank { state.today }) { patrolDateStart = it } },
                                                    onClear = if (patrolDateStart.isNotBlank()) { { patrolDateStart = "" } } else null,
                                                )
                                                ClientDatePickerField(
                                                    label = "Sampai",
                                                    value = patrolDateEnd,
                                                    placeholder = "Semua tanggal",
                                                    modifier = Modifier.weight(1f),
                                                    onPick = { showIsoDatePicker(context, patrolDateEnd.ifBlank { state.today }) { patrolDateEnd = it } },
                                                    onClear = if (patrolDateEnd.isNotBlank()) { { patrolDateEnd = "" } } else null,
                                                )
                                            }
                                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf(
                                                    "all" to "Semua Kat",
                                                    "activity" to "Aktivitas",
                                                    "gate" to "Gerbang",
                                                    "incident" to "Insiden",
                                                    "handover" to "Serah Terima",
                                                ).forEach { (k, lbl) ->
                                                    FilterChip(selected = patrolCategory == k, onClick = { patrolCategory = k }, label = { Text(lbl, fontSize = 11.sp) })
                                                }
                                            }
                                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                listOf(
                                                    "all" to "Semua Fokus",
                                                    "open" to "Open",
                                                    "emergency" to "Darurat",
                                                    "late_sla" to "SLA Telat",
                                                ).forEach { (k, lbl) ->
                                                    FilterChip(selected = patrolScope == k, onClick = { patrolScope = k }, label = { Text(lbl, fontSize = 11.sp) })
                                                }
                                            }
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    enabled = !patrolLoading,
                                                    modifier = Modifier.weight(1f),
                                                    colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Navy),
                                                    onClick = { refreshPatrol(patrolRouteId) },
                                                ) { Text(if (patrolLoading) "Memuat..." else "Terapkan Filter", fontSize = 12.sp) }
                                                OutlinedButton(
                                                    enabled = !patrolExporting && currentSiteId > 0,
                                                    onClick = {
                                                        scope.launch {
                                                            patrolExporting = true
                                                            val res = withContext(Dispatchers.IO) {
                                                                runtime.auth.authorized(snapshot.accountReference) { session ->
                                                                    clientApi.downloadPatrolCsv(
                                                                        accessToken = session.accessToken,
                                                                        deviceSessionId = session.deviceSessionId,
                                                                        siteId = currentSiteId,
                                                                        dateStart = patrolDateStart,
                                                                        dateEnd = patrolDateEnd,
                                                                        category = patrolCategory,
                                                                        scope = patrolScope,
                                                                    )
                                                                }
                                                            }
                                                            patrolExporting = false
                                                            when (res) {
                                                                is MobileResult.Success -> {
                                                                    val (fname, bytes) = res.value
                                                                    runCatching {
                                                                        shareExportedBytes(context, fname, bytes, "text/csv", "Export Patroli Ops CSV")
                                                                    }.onFailure { err ->
                                                                        notify(err.message ?: "Gagal membuka chooser CSV.", true)
                                                                    }
                                                                }
                                                                is MobileResult.Failure -> notify(res.error.message, true)
                                                            }
                                                        }
                                                    },
                                                ) { Text(if (patrolExporting) "..." else "CSV", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                            }
                                        }
                                    }
                                }
                                if (po.events.isEmpty()) {
                                    item {
                                        ClientCard {
                                            Text("Belum ada log Patroli Ops yang cocok dengan filter.", fontSize = 12.sp, color = palette.muted)
                                        }
                                    }
                                } else {
                                    items(po.events, key = { it.id }) { ev ->
                                        ClientCard(modifier = Modifier.clickable { selectedPatrolEvent = ev }) {
                                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    "${ev.category.uppercase()} · ${ev.employeeName}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.5.sp,
                                                    color = palette.ink,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                StatusTag(ev.status.uppercase(), ev.status.equals("resolved", true) || ev.status.equals("closed", true))
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(ev.note, fontSize = 12.sp, color = palette.muted)
                                            val extraMeta = buildList {
                                                if (ev.isEmergency) add("DARURAT")
                                                if (ev.slaStatus.isNotBlank()) add("SLA: ${ev.slaStatus.uppercase()}")
                                                if (ev.vehiclePlate.isNotBlank()) add("Nopol: ${ev.vehiclePlate}")
                                                add(ev.severity.uppercase())
                                                if (ev.createdAt.isNotBlank()) add(ev.createdAt)
                                            }
                                            Text(extraMeta.joinToString(" • "), fontSize = 10.5.sp, color = if (ev.isEmergency) palette.red else palette.muted)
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
                                    SectionHeader(strings.payrollTitle, strings.payrollSubtitle)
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
                                        CircularProgressIndicator(color = palette.ink)
                                    }
                                }
                            } else if (payrollPeriods.orEmpty().isEmpty()) {
                                item {
                                    ClientCard {
                                        Text("Belum ada periode timesheet/payroll untuk site ini.", fontSize = 12.5.sp, color = palette.muted)
                                    }
                                }
                            } else {
                                items(payrollPeriods.orEmpty(), key = { it.id }) { p ->
                                    ClientCard {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text("${p.periodStart} s/d ${p.periodEnd}", fontWeight = FontWeight.Bold, color = palette.ink)
                                            StatusTag(
                                                if (p.payrollReady) "SIAP PAYROLL" else p.timesheetStatus.uppercase(),
                                                p.payrollReady || p.timesheetStatus.equals("locked", true),
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        InfoRow("Pegawai Timesheet", "${p.approvedTimesheetCount}/${p.employeeCount} approved")
                                        InfoRow("Status Timesheet", p.timesheetStatus)
                                        InfoRow("Status Overtime", p.overtimeStatus)
                                        InfoRow("Lembur Disetujui", "${p.approvedOvertimeMinutes} menit")
                                        InfoRow("Lembur Pending", "${p.pendingOvertimeCount} pengajuan")
                                        if (!p.lockedAt.isNullOrBlank()) InfoRow("Dikunci Pada", p.lockedAt)
                                        if (p.pendingOvertimeCount > 0 && tabs.any { it.first == 1 }) {
                                            TextButton(onClick = { activeTab = 1 }) {
                                                Text("Review Overtime Pending di Tab Approval →", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        6 -> {
                            item {
                                SectionHeader(strings.settingsTitle, strings.settingsSubtitle)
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
                                                Text("Pengaturan User & Role", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = palette.ink)
                                                Text("${state.clientUsers.size} user client terdaftar (maks. 2)", fontSize = 11.5.sp, color = palette.muted)
                                            }
                                            if (state.canAddClientUsers) {
                                                Button(
                                                    onClick = { showAddUserDialog = true },
                                                    colors = ButtonDefaults.buttonColors(containerColor = palette.teal),
                                                ) { Text("+ User") }
                                            }
                                        }
                                        if (state.clientUsers.isEmpty()) {
                                            Text("Belum ada user client.", fontSize = 12.sp, color = palette.muted)
                                        } else {
                                            state.clientUsers.forEach { cu ->
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = palette.surfaceAlt,
                                                    border = BorderStroke(1.dp, palette.border),
                                                    modifier = Modifier.fillMaxWidth(),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Column(modifier = Modifier.weight(1f)) {
                                                            Text(cu.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.ink)
                                                            Text("${cu.email} • ${cu.role}", fontSize = 11.5.sp, color = palette.muted)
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
                                        Text("Pengaturan Password & Keamanan", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = palette.ink)
                                        Text(
                                            if (state.mustChangePassword) "Password akun masih default. Segera ganti untuk keamanan." else "Kelola kata sandi akses akun Client.",
                                            fontSize = 12.sp,
                                            color = if (state.mustChangePassword) palette.amber else palette.muted,
                                        )
                                        Button(
                                            modifier = Modifier.fillMaxWidth(),
                                            colors = ButtonDefaults.buttonColors(containerColor = ClientThemeTokens.Navy),
                                            onClick = { showChangePasswordDialog = true },
                                        ) { Text("Ganti Password") }
                                    }
                                }
                            }
                            // Kartu 3 (Open): Profil PIC & Preferensi Tampilan
                            item {
                                val picName = state.clientPic?.name?.ifBlank { snapshot.displayName } ?: snapshot.displayName
                                val picInitials = picName.split(" ").filter { it.isNotBlank() }.take(2)
                                    .joinToString("") { it.first().uppercaseChar().toString() }.ifBlank { "PC" }
                                ClientCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(strings.appearanceCardTitle, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = palette.ink)
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Surface(shape = CircleShape, color = ClientThemeTokens.Navy) {
                                                ClientPicAvatar(
                                                    photo = picPhoto,
                                                    busy = picPhotoBusy,
                                                    initials = picInitials,
                                                    sizeDp = 48,
                                                    onClick = { showPicPhotoDialog = true },
                                                )
                                            }
                                            Column(Modifier.weight(1f)) {
                                                Text(strings.picPhotoLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.ink)
                                                Text(picName, fontSize = 11.5.sp, color = palette.muted)
                                            }
                                            OutlinedButton(onClick = { showPicPhotoDialog = true }) {
                                                Text(strings.changePhotoButton, fontSize = 11.5.sp)
                                            }
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(strings.darkModeLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.ink)
                                                Text(if (isDark) "Dark Mode" else "Light Mode", fontSize = 11.5.sp, color = palette.muted)
                                            }
                                            Switch(
                                                checked = isDark,
                                                onCheckedChange = { toggleThemeMode(it) },
                                                colors = SwitchDefaults.colors(checkedTrackColor = palette.teal),
                                            )
                                        }
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(strings.languageLabel, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.ink)
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                FilterChip(selected = lang == "id", onClick = { toggleLanguage("id") }, label = { Text("ID") })
                                                FilterChip(selected = lang == "en", onClick = { toggleLanguage("en") }, label = { Text("EN") })
                                            }
                                        }
                                    }
                                }
                            }
                            if (isClientAdmin && state.policy.auditLog) {
                                item {
                                    ClientCard {
                                        Text("Audit Log Aktivitas (${state.clientAuditLogs.size})", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = palette.ink)
                                        Spacer(Modifier.height(6.dp))
                                        if (state.clientAuditLogs.isEmpty()) {
                                            Text("Belum ada catatan audit pada client ini.", fontSize = 12.sp, color = palette.muted)
                                        } else {
                                            state.clientAuditLogs.take(15).forEach { log ->
                                                Column(Modifier.padding(vertical = 4.dp)) {
                                                    Text("${log.action} • ${log.actorEmail}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = palette.ink)
                                                    Text("${log.summary} (${log.createdAt})", fontSize = 11.sp, color = palette.muted)
                                                }
                                            }
                                        }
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
                                                    Text("Employee Capability (Site Policy)", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = palette.ink)
                                                    Text("$enabledCapCount/${state.capabilities.size} fasilitas aktif", fontSize = 11.5.sp, color = palette.muted)
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = palette.chipBg,
                                                    border = BorderStroke(1.dp, palette.border),
                                                ) {
                                                    Text(
                                                        if (capabilityCardExpanded) "▲ Tutup" else "▼ Buka",
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = palette.ink,
                                                    )
                                                }
                                            }
                                            if (capabilityCardExpanded) {
                                                state.capabilities.forEach { cap ->
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = palette.surfaceAlt,
                                                        border = BorderStroke(1.dp, palette.border),
                                                        modifier = Modifier.fillMaxWidth(),
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(cap.label, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = palette.ink)
                                                                Text(cap.domain, fontSize = 11.sp, color = palette.muted)
                                                            }
                                                            Switch(
                                                                checked = capDraft[cap.key] ?: cap.enabled,
                                                                enabled = state.canManagePolicies,
                                                                onCheckedChange = { checked -> capDraft[cap.key] = checked },
                                                                colors = SwitchDefaults.colors(checkedTrackColor = palette.teal),
                                                            )
                                                        }
                                                    }
                                                }
                                                if (state.canManagePolicies) {
                                                    Button(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        colors = ButtonDefaults.buttonColors(containerColor = palette.teal),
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
    }
    }

    timesheetDecisionTarget?.let { (ts, decision) ->
        AlertDialog(
            onDismissRequest = { if (!timesheetDecisionBusy) timesheetDecisionTarget = null },
            title = { Text(if (decision == "approve") "Setujui Timesheet" else "Tolak Timesheet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${ts.employeeName} • ${ts.periodStart} s/d ${ts.periodEnd}", fontSize = 12.5.sp)
                    OutlinedTextField(
                        value = timesheetDecisionNote,
                        onValueChange = { timesheetDecisionNote = it },
                        label = { Text(if (decision == "reject") "Alasan penolakan (wajib)" else "Catatan (opsional)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !timesheetDecisionBusy,
                    onClick = {
                        if (decision == "reject" && timesheetDecisionNote.isBlank()) {
                            notify("Alasan penolakan timesheet wajib diisi.", true)
                            return@Button
                        }
                        val siteId = state.site?.id ?: return@Button
                        scope.launch {
                            timesheetDecisionBusy = true
                            val res = withContext(Dispatchers.IO) {
                                runtime.auth.authorized(snapshot.accountReference) { session ->
                                    clientApi.decideTimesheet(
                                        session.accessToken, session.deviceSessionId,
                                        siteId, ts.id, decision, timesheetDecisionNote,
                                    )
                                }
                            }
                            timesheetDecisionBusy = false
                            when (res) {
                                is MobileResult.Success -> {
                                    notify(res.value)
                                    timesheetDecisionTarget = null
                                    val refreshed = withContext(Dispatchers.IO) {
                                        runtime.auth.authorized(snapshot.accountReference) { session ->
                                            clientApi.fetchTimesheets(session.accessToken, session.deviceSessionId, siteId)
                                        }
                                    }
                                    if (refreshed is MobileResult.Success) timesheetItems = refreshed.value
                                }
                                is MobileResult.Failure -> notify(res.error.message, true)
                            }
                        }
                    },
                ) { Text(if (timesheetDecisionBusy) "..." else "Konfirmasi") }
            },
            dismissButton = {
                TextButton(enabled = !timesheetDecisionBusy, onClick = { timesheetDecisionTarget = null }) { Text("Batal") }
            },
        )
    }

    if (showPicPhotoDialog) {
        ClientPicPhotoPickerDialog(
            busy = picPhotoBusy,
            onCamera = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    picCameraLauncher.launch(null)
                } else {
                    picCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onPickFile = { picGalleryLauncher.launch("image/*") },
            onDismiss = { showPicPhotoDialog = false },
        )
    }

    selectedPatrolEvent?.let { ev ->
        AlertDialog(
            onDismissRequest = { selectedPatrolEvent = null },
            title = { Text("Detail Patroli #${ev.id}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    InfoRow("Pelapor", ev.employeeName)
                    InfoRow("Kategori", ev.category.uppercase())
                    if (ev.eventType.isNotBlank()) InfoRow("Tipe", ev.eventType)
                    InfoRow("Severity", ev.severity.uppercase())
                    InfoRow("Status", ev.status.uppercase())
                    if (ev.slaStatus.isNotBlank()) InfoRow("SLA", ev.slaStatus.uppercase())
                    if (ev.isEmergency) InfoRow("Darurat", "YA")
                    if (ev.createdAt.isNotBlank()) InfoRow("Dibuat", ev.createdAt)
                    if (ev.acknowledgedAt.isNotBlank()) InfoRow("Direspon", ev.acknowledgedAt)
                    if (ev.resolvedAt.isNotBlank()) InfoRow("Diselesaikan", ev.resolvedAt)
                    ev.responseMinutes?.let { InfoRow("Respon", "${String.format(Locale.US, "%.1f", it)} mnt") }
                    ev.resolutionMinutes?.let { InfoRow("Resolusi", "${String.format(Locale.US, "%.1f", it)} mnt") }
                    if (ev.direction.isNotBlank()) InfoRow("Arah Gerbang", ev.direction.uppercase())
                    if (ev.vehiclePlate.isNotBlank()) InfoRow("Kendaraan", "${ev.vehiclePlate} (${ev.vehicleType.ifBlank { "-" }})")
                    if (ev.gpsAccuracy.isNotBlank()) InfoRow("Akurasi GPS", ev.gpsAccuracy)
                    Spacer(Modifier.height(4.dp))
                    Text("Catatan Lapangan:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(ev.note.ifBlank { "-" }, fontSize = 12.sp)
                    if (ev.supervisorNote.isNotBlank()) {
                        Text("Catatan Supervisor:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text(ev.supervisorNote, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { selectedPatrolEvent = null }) { Text("Tutup") } },
        )
    }

    val activeSite = state.site
    if (showEditSiteDialog && activeSite != null) {
        var name by remember(activeSite.id) { mutableStateOf(activeSite.name) }
        var timezone by remember(activeSite.id) { mutableStateOf(activeSite.timezone) }
        var lat by remember(activeSite.id) { mutableStateOf(activeSite.latitude?.toString().orEmpty()) }
        var lon by remember(activeSite.id) { mutableStateOf(activeSite.longitude?.toString().orEmpty()) }
        var radius by remember(activeSite.id) { mutableStateOf(activeSite.radiusMeters.toString()) }
        var notes by remember(activeSite.id) { mutableStateOf(activeSite.notes) }
        var gpsBusy by remember(activeSite.id) { mutableStateOf(false) }
        var gpsNote by remember(activeSite.id) { mutableStateOf<String?>(null) }
        var gpsIsError by remember(activeSite.id) { mutableStateOf(false) }

        fun captureSiteGps() {
            if (gpsBusy) return
            gpsBusy = true
            gpsNote = "Mengambil koordinat GPS..."
            gpsIsError = false
            scope.launch {
                try {
                    val fix = captureForegroundLocation(context)
                    lat = String.format(Locale.US, "%.6f", fix.latitude)
                    lon = String.format(Locale.US, "%.6f", fix.longitude)
                    gpsNote = "Koordinat diisi (akurasi ±${fix.accuracyMeters.toInt()} m)"
                    gpsIsError = false
                } catch (exc: Exception) {
                    gpsNote = exc.message ?: "Gagal mengambil koordinat GPS."
                    gpsIsError = true
                } finally {
                    gpsBusy = false
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showEditSiteDialog = false },
            title = { Text("Edit Site") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Site") })
                    OutlinedTextField(value = timezone, onValueChange = { timezone = it }, label = { Text("Timezone") })
                    OutlinedTextField(value = lat, onValueChange = { lat = it }, label = { Text("Latitude") })
                    OutlinedTextField(value = lon, onValueChange = { lon = it }, label = { Text("Longitude") })
                    OutlinedButton(
                        enabled = !gpsBusy,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (hasPreciseLocation(context)) {
                                captureSiteGps()
                            } else {
                                pendingGpsAction = { captureSiteGps() }
                                gpsPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ),
                                )
                            }
                        },
                    ) {
                        AttendanceIcon(AttendanceGlyph.Gps, Modifier.size(16.dp), ClientThemeTokens.Teal)
                        Spacer(Modifier.width(6.dp))
                        Text(if (gpsBusy) "Mengambil GPS..." else "Ambil Koordinat GPS Sekarang", fontSize = 12.sp)
                    }
                    gpsNote?.let { msg ->
                        Text(
                            msg,
                            fontSize = 11.sp,
                            color = if (gpsIsError) ClientThemeTokens.Red else ClientThemeTokens.Teal,
                        )
                    }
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
        var endDate by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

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
                    ClientOptionChipGroup(
                        label = "Jenis Kelamin",
                        options = listOf("Laki-laki", "Perempuan"),
                        selected = gender,
                        onSelect = { gender = it },
                    )
                    ClientOptionChipGroup(
                        label = "Status Nikah",
                        options = listOf("Belum menikah", "Menikah", "Cerai"),
                        selected = marital,
                        onSelect = { marital = it },
                    )
                    OutlinedTextField(value = jobTitle, onValueChange = { jobTitle = it }, label = { Text("Jabatan (Opsional)") })
                    ClientDatePickerField(
                        label = "Mulai",
                        value = startDate,
                        onPick = { showIsoDatePicker(context, startDate) { startDate = it } },
                    )
                    ClientDatePickerField(
                        label = "Selesai (Opsional)",
                        value = endDate,
                        placeholder = "Pilih tanggal (opsional)",
                        onPick = { showIsoDatePicker(context, endDate.ifBlank { startDate }) { endDate = it } },
                        onClear = if (endDate.isNotBlank()) { { endDate = "" } } else null,
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan (Opsional)") })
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
                                    endDate.trim(), notes.trim(),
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
        var newPw2 by remember { mutableStateOf("") }
        var pwError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("Ganti Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = curPw, onValueChange = { curPw = it; pwError = null },
                        label = { Text("Password Saat Ini") },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    OutlinedTextField(
                        value = newPw, onValueChange = { newPw = it; pwError = null },
                        label = { Text("Password Baru (min 6 karakter)") },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    OutlinedTextField(
                        value = newPw2, onValueChange = { newPw2 = it; pwError = null },
                        label = { Text("Ulangi Password Baru") },
                        visualTransformation = PasswordVisualTransformation(),
                    )
                    pwError?.let { err ->
                        Text(err, fontSize = 11.5.sp, color = ClientThemeTokens.Red)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        curPw.isBlank() -> {
                            pwError = "Password saat ini wajib diisi."
                            return@Button
                        }
                        newPw.length < 6 -> {
                            pwError = "Password baru minimal 6 karakter."
                            return@Button
                        }
                        newPw != newPw2 -> {
                            pwError = "Konfirmasi password baru tidak sama."
                            return@Button
                        }
                    }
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
                    ClientOptionChipGroup(
                        label = "Jenis Kelamin",
                        options = listOf("Laki-laki", "Perempuan"),
                        selected = gender,
                        onSelect = { gender = it },
                    )
                    ClientOptionChipGroup(
                        label = "Status Nikah",
                        options = listOf("Belum menikah", "Menikah", "Cerai"),
                        selected = marital,
                        onSelect = { marital = it },
                    )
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
    val palette = LocalClientPalette.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isDanger) Color(0xFFFEE2E2) else palette.chipBg,
        border = BorderStroke(1.dp, if (isDanger) Color(0xFFFCA5A5) else palette.border),
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            AttendanceIcon(
                icon = glyph,
                modifier = Modifier.size(16.dp),
                tint = if (isDanger) Color(0xFF991B1B) else palette.ink,
            )
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    val palette = LocalClientPalette.current
    Column {
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = palette.ink)
        Text(subtitle, fontSize = 12.sp, color = palette.muted)
    }
}

@Composable
private fun ClientCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = LocalClientPalette.current.surface,
    borderColor: Color = LocalClientPalette.current.border,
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
    val palette = LocalClientPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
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
                Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = palette.muted)
                Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = palette.ink)
                Text(meta, fontSize = 11.sp, color = palette.muted)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val palette = LocalClientPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 12.sp, color = palette.muted)
        Spacer(Modifier.width(8.dp))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palette.ink)
    }
}

@Composable
private fun StatusTag(label: String, enabled: Boolean) {
    val palette = LocalClientPalette.current
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (enabled) {
            if (palette.isDark) Color(0xFF064E3B) else Color(0xFFD1FAE5)
        } else {
            palette.chipBg
        },
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) {
                if (palette.isDark) Color(0xFF6EE7B7) else Color(0xFF065F46)
            } else {
                palette.muted
            },
        )
    }
}

private fun showIsoDatePicker(
    context: Context,
    currentIso: String,
    onPicked: (String) -> Unit,
) {
    val initial = runCatching { LocalDate.parse(currentIso.trim()) }.getOrElse { LocalDate.now() }
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            onPicked(String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth))
        },
        initial.year,
        initial.monthValue - 1,
        initial.dayOfMonth,
    ).show()
}

@Composable
private fun ClientDatePickerField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    placeholder: String = "Pilih tanggal",
    onPick: () -> Unit,
    onClear: (() -> Unit)? = null,
) {
    val palette = LocalClientPalette.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onPick),
        shape = RoundedCornerShape(10.dp),
        color = palette.surfaceAlt,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = palette.muted)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = value.ifBlank { placeholder },
                    fontSize = 13.sp,
                    fontWeight = if (value.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (value.isNotBlank()) palette.ink else palette.muted,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (onClear != null) {
                    Text(
                        "Hapus",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.red,
                        modifier = Modifier.clickable(onClick = onClear),
                    )
                }
                AttendanceIcon(AttendanceGlyph.Calendar, Modifier.size(16.dp), palette.ink)
            }
        }
    }
}

@Composable
private fun ClientOptionChipGroup(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    val palette = LocalClientPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.muted)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { option ->
                val isSelected = selected.equals(option, ignoreCase = true)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(option) },
                    label = { Text(option, fontSize = 12.sp) },
                )
            }
        }
    }
}
