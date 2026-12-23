package id.my.feira.app.hris.mobile.attendance

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import id.my.feira.app.hris.mobile.R

internal data class AttendanceSuccessAlertState(
    val title: String,
    val timeText: String,
    val isCheckin: Boolean = true,
)

internal object AttendanceColors {
    val Navy = Color(0xFF102D51)
    val Teal = Color(0xFF087F79)
    val Blue = Color(0xFF2677A0)
    val Gold = Color(0xFFC19945)
    val Muted = Color(0xFF6B7B8C)
    val Paper = Color(0xFFFFFCF5)
}

internal fun isMockPage(name: String): Boolean = when (name.lowercase().trim()) {
    "presensi", "masuk / pulang", "antrean", "jadwal", "izin", "lembur", "overtime", "koreksi", "data record", "report", "notifikasi", "gaji", "persetujuan tim", "document", "profile", "laporan", "info update", "pengumuman", "finance", "tukar tugas", "tukar jaga", "logistik", "catatan logistik", "logistik & registrasi", "logistics", "id_card", "id card", "idcard", "kartu id", "guard tour", "guard_tour", "patroli ops", "patrol ops", "patrol_ops", "patroli", "komunikasi", "chat", "incident" -> false
    else -> true
}

/** Presentation only. Null actions open a labelled mock, never pretend to save data. */
@Composable
internal fun AttendanceDashboard(
    displayName: String,
    profilePhotoContent: @Composable () -> Unit,
    today: AttendanceTodayContext?,
    jobTitle: String = "",
    loading: Boolean,
    error: String?,
    receipt: AttendanceReceipt?,
    selectedMethod: String,
    hasSelfie: Boolean,
    selfieBitmap: Bitmap? = null,
    hasQr: Boolean,
    canCheckin: Boolean,
    canCheckout: Boolean,
    deviceTime: String,
    onRefresh: () -> Unit,
    onSelfie: () -> Unit,
    onSelectGps: () -> Unit,
    onScanQr: () -> Unit,
    onCheckin: () -> Unit,
    onCheckout: () -> Unit,
    onDirectCheckin: () -> Unit = {},
    onDirectCheckout: () -> Unit = {},
    onLogout: () -> Unit,
    availableSections: List<String>,
    leaveRequestEnabled: Boolean = true,
    leaveDisabledReason: String? = null,
    bulkRegularizationEnabled: Boolean = false,
    allowedLeaveTypes: List<Pair<String, String>> = emptyList(),
    onOpenSection: (String) -> Unit,
    selfieContent: @Composable () -> Unit,
    gpsBusy: Boolean = false,
    gpsAccuracyMeters: Float? = null,
    internetAvailable: Boolean = false,
    radiusDistanceMeters: Float? = null,
    onCaptureGps: () -> Unit = {},
    designPreview: Boolean = false,
    accountReference: String = "",
    awamDutyOverride: Boolean? = null,
    gpsLatitude: Double? = null,
    gpsLongitude: Double? = null,
    isVisitLocationShared: Boolean = false,
    visitNoteText: String = "",
    onToggleVisitShare: () -> Unit = {},
    onVisitNoteChanged: (String) -> Unit = {},
    emergencyDutyChecked: Boolean = false,
    onToggleEmergencyDuty: (Boolean) -> Unit = {},
    canGuardTourSetup: Boolean = false,
    commChatEnabled: Boolean = true,
    commAnnouncementEnabled: Boolean = true,
    commIncidentEnabled: Boolean = true,
    canBreakAction: Boolean = false,
    onBreakStart: () -> Unit = {},
    onBreakEnd: () -> Unit = {},
) {
    val colors = lightColorScheme(
        primary = AttendanceColors.Navy, secondary = AttendanceColors.Teal,
        background = Color(0xFFF3F5F3), surface = Color.White,
        onSurface = AttendanceColors.Navy, onBackground = AttendanceColors.Navy,
        onSurfaceVariant = AttendanceColors.Muted,
        outlineVariant = Color(0xFFDFE8EA),
    )
    MaterialTheme(colorScheme = colors, typography = MaterialTheme.typography) {
        val resolvedJobTitle = jobTitle.ifBlank { today?.jobTitle.orEmpty() }.ifBlank { "Security Officer" }
        var mockTitle by remember { mutableStateOf<String?>(null) }
        var showMenu by remember { mutableStateOf(false) }
        var showLogout by remember { mutableStateOf(false) }
        var showWorkingLogoutBlocked by remember { mutableStateOf(false) }
        var showSelfie by remember { mutableStateOf(false) }
        var showLogisticsModal by remember { mutableStateOf(false) }
        var activePage by remember { mutableStateOf("Masuk / Pulang") }
        var activeSubTab by remember { mutableStateOf("") }
        var hideHeaderBars by remember { mutableStateOf(true) }
        var successAlertData by remember { mutableStateOf<AttendanceSuccessAlertState?>(null) }
        val context = androidx.compose.ui.platform.LocalContext.current
        var isAwamMode by remember {
            mutableStateOf(
                context.getSharedPreferences("hris_mobile_ui_mode", android.content.Context.MODE_PRIVATE)
                    .getBoolean("awam_mode", false)
            )
        }
        val toggleAwamMode = {
            val next = !isAwamMode
            isAwamMode = next
            showMenu = false
            context.getSharedPreferences("hris_mobile_ui_mode", android.content.Context.MODE_PRIVATE)
                .edit().putBoolean("awam_mode", next).apply()
            android.widget.Toast.makeText(
                context,
                if (next) "Mode Simple Aktif" else "Mode Standar Aktif",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
        var lastHandledReceiptId by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(receipt) {
            val currentReceipt = receipt
            if (currentReceipt != null && currentReceipt.receiptId != lastHandledReceiptId) {
                lastHandledReceiptId = currentReceipt.receiptId
                val isCheckin = currentReceipt.action.equals("checkin", ignoreCase = true) ||
                    currentReceipt.action.equals("break_start", ignoreCase = true) ||
                    currentReceipt.message.contains("masuk", ignoreCase = true)
                val alertTitle = when (currentReceipt.action.lowercase()) {
                    "break_start" -> "Break In Tercatat"
                    "break_end" -> "Break Out Tercatat"
                    else -> if (isCheckin) "Cek In Berhasil" else "Cek Out Berhasil"
                }

                val timeDisplay = when {
                    !currentReceipt.time.isNullOrBlank() && currentReceipt.time.count { it == ':' } >= 2 -> {
                        "${currentReceipt.time} WIB"
                    }
                    !currentReceipt.occurredAt.isBlank() && currentReceipt.occurredAt.contains("T") -> {
                        try {
                            val raw = currentReceipt.occurredAt.substringAfter("T").take(8)
                            "$raw WIB"
                        } catch (_: Exception) {
                            "$deviceTime WIB"
                        }
                    }
                    else -> "$deviceTime WIB"
                }

                successAlertData = AttendanceSuccessAlertState(
                    title = alertTitle,
                    timeText = timeDisplay,
                    isCheckin = isCheckin
                )
            }
        }

        LaunchedEffect(successAlertData) {
            if (successAlertData != null) {
                delay(4500L)
                successAlertData = null
            }
        }

        LaunchedEffect(activePage) {
            if (activePage != "Masuk / Pulang") {
                hideHeaderBars = true
            }
        }

        fun openSection(label: String) {
            val normalized = label.lowercase().trim()
            when (normalized) {
                "logistik", "catatan logistik", "catatan_logistik", "seragam", "logistics" -> {
                    showLogisticsModal = true
                }
                "presensi", "masuk / pulang" -> {
                    activePage = "Masuk / Pulang"
                    activeSubTab = ""
                }
                "gaji", "finance" -> {
                    activePage = "Data record"
                    activeSubTab = "finance"
                }
                "koreksi", "form koreksi", "form_koreksi" -> {
                    activePage = "Izin"
                    activeSubTab = "form_koreksi"
                }
                "antrean", "outbox" -> {
                    activePage = "Report"
                    activeSubTab = "antrean"
                }
                "notifikasi", "info update", "info_update", "pemberitahuan" -> {
                    activePage = "Jadwal"
                    activeSubTab = "info_update"
                }
                "pengumuman", "announcements" -> {
                    activePage = "Jadwal"
                    activeSubTab = "pengumuman"
                }
                "schedule", "jadwal" -> {
                    activePage = "Jadwal"
                    activeSubTab = "schedule"
                }
                "form izin", "form_izin", "izin" -> {
                    if (!leaveRequestEnabled) return
                    activePage = "Izin"
                    activeSubTab = "form_izin"
                }
                "lembur", "overtime" -> {
                    activePage = "Izin"
                    activeSubTab = "lembur"
                }
                "document", "vault", "document vault" -> {
                    activePage = "Data record"
                    activeSubTab = "document"
                }
                "id_card", "idcard", "id card", "kartu nama", "kartu id", "id card digital", "digital id" -> {
                    activePage = "Data record"
                    activeSubTab = "id_card"
                }
                "data record", "data_record", "records", "profile", "profile archive", "biodata" -> {
                    activePage = "Data record"
                    activeSubTab = "profile"
                }
                "laporan", "report" -> {
                    activePage = "Report"
                    activeSubTab = "laporan"
                }
                "tukar jaga", "tukar_jaga", "tukar tugas", "tukar_tugas", "shift swap", "swap" -> {
                    activePage = "Tukar Tugas"
                    activeSubTab = ""
                }
                "persetujuan tim", "persetujuan_tim", "team approval", "team_approval", "danru" -> {
                    activePage = "Persetujuan Tim"
                    activeSubTab = ""
                }
                "guard tour", "guard_tour" -> {
                    activePage = "Guard Tour"
                    activeSubTab = ""
                }
                "patroli ops", "patrol ops", "patrol_ops", "patroli" -> {
                    activePage = "Patroli Ops"
                    activeSubTab = ""
                }
                "komunikasi", "chat", "incident" -> {
                    activePage = "Komunikasi"
                    activeSubTab = ""
                }
                else -> {
                    activePage = when {
                        label.equals("Presensi", true) -> "Masuk / Pulang"
                        label.equals("Data record", true) -> "Data record"
                        label.equals("Report", true) -> "Report"
                        label.equals("Jadwal", true) -> "Jadwal"
                        label.equals("Izin", true) -> "Izin"
                        label.equals("Antrean", true) -> "Antrean"
                        label.equals("Koreksi", true) -> "Koreksi"
                        label.equals("Gaji", true) -> "Gaji"
                        label.equals("Tukar Tugas", true) -> "Tukar Tugas"
                        label.equals("Persetujuan Tim", true) -> "Persetujuan Tim"
                        else -> label
                    }
                    activeSubTab = ""
                }
            }
        }
        val isWorking = awamDutyOverride ?: (today?.dutyStatus == DutyStatus.ON_DUTY || (today?.checkinTime != null && today.checkoutTime == null))
        Box(Modifier.fillMaxSize()) {
            if (isAwamMode && activePage == "Masuk / Pulang") {
                AwamDashboardPage(
                    displayName = displayName,
                    jobTitle = resolvedJobTitle,
                    today = today,
                    isWorking = isWorking,
                    loading = loading,
                    error = error,
                    emergencyDutyChecked = emergencyDutyChecked,
                    onToggleEmergencyDuty = onToggleEmergencyDuty,
                    profilePhotoContent = profilePhotoContent,
                    onDirectCheckin = onDirectCheckin,
                    onDirectCheckout = onDirectCheckout,
                    onOpenSection = { openSection(it) },
                    onToggleAwamMode = toggleAwamMode,
                    onLogout = {
                        if (isWorking) {
                            showWorkingLogoutBlocked = true
                        } else {
                            onLogout()
                        }
                    },
                )
            } else {
                AttendanceWaves(Modifier.matchParentSize())
                Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {

                // Bar 1 & Bar 2: Logo and Navy Profile Banner with Smooth Slide-Up Animation
                AnimatedVisibility(
                    visible = !hideHeaderBars || activePage == "Masuk / Pulang",
                    enter = expandVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) +
                            slideInVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { -it } +
                            fadeIn(animationSpec = tween(250)),
                    exit = shrinkVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) +
                           slideOutVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { -it } +
                           fadeOut(animationSpec = tween(250))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Color(0xFFFFFDF5),
                            border = BorderStroke(1.dp, Brush.linearGradient(listOf(Color(0xFFFFE7A0), Color(0xFFFFD452)))),
                            shadowElevation = 6.dp
                        ) {
                            Box(modifier = Modifier.background(Brush.linearGradient(
                                colors = listOf(Color(0xFFFFFFFF), Color(0xFFFFF5D6))
                            ))) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    val headerLogoShimmer = rememberInfiniteTransition(label = "header-logo-shimmer")
                                    val headerLogoSweep by headerLogoShimmer.animateFloat(
                                        initialValue = -0.6f,
                                        targetValue = 1.6f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(durationMillis = 2800, easing = LinearEasing),
                                            repeatMode = RepeatMode.Restart,
                                        ),
                                        label = "header-logo-sweep",
                                    )
                                    Image(
                                        painterResource(R.drawable.gmi_logo),
                                        "Logo Group Mitra Indonesia",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .width(78.dp)
                                            .height(38.dp)
                                            .graphicsLayer(compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen)
                                            .drawWithContent {
                                                drawContent()
                                                val w = size.width
                                                val h = size.height
                                                val startX = headerLogoSweep * w
                                                drawRect(
                                                    brush = Brush.linearGradient(
                                                        colors = listOf(
                                                            Color.Transparent,
                                                            Color.White.copy(alpha = 0.65f),
                                                            Color.Transparent,
                                                        ),
                                                        start = Offset(startX - w * 0.35f, 0f),
                                                        end = Offset(startX + w * 0.35f, h),
                                                    ),
                                                    blendMode = androidx.compose.ui.graphics.BlendMode.SrcAtop,
                                                )
                                            },
                                    )
                                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                        Text("PT. Group Mitra Indonesia", fontWeight = FontWeight.Bold, fontSize = 15.sp,
                                            color = AttendanceColors.Navy)
                                        Text("H R I S", fontSize = 10.sp, letterSpacing = 2.sp, color = AttendanceColors.Muted)
                                    }
                                    RoundAction(AttendanceGlyph.Exit, "Keluar") {
                                        if (isWorking) {
                                            showWorkingLogoutBlocked = true
                                        } else {
                                            showLogout = true
                                        }
                                    }
                                }
                            }
                        }
                        if (designPreview) Notice("PRATINJAU DESAIN • DATA CONTOH", false)
                        Surface(shape = RoundedCornerShape(24.dp), color = AttendanceColors.Navy) {
                            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(
                                listOf(AttendanceColors.Navy, Color(0xFF124E68), AttendanceColors.Teal)))) {
                                HeroArchitecture(Modifier.matchParentSize())
                                AttendanceHeaderGrid(
                                    displayName = displayName, jobTitle = resolvedJobTitle, today = today, deviceTime = deviceTime,
                                    profilePhotoContent = profilePhotoContent,
                                    onMenu = { if (!isAwamMode) showMenu = true },
                                    onMenuDoubleClick = {
                                        showMenu = false
                                        toggleAwamMode()
                                    },
                                    onNotifications = { openSection("notifikasi") },
                                )
                            }
                        }
                    }
                }

                // Toolbar Pengontrol Hide Bar & Indikator Halaman (Khusus Halaman Sekunder)
                if (activePage != "Masuk / Pulang") {
                    val mock = isMockPage(activePage)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (mock) androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFEF2F2), Color(0xFFFEF2F2)))
                                    else androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFE7A0)))
                                )
                                .border(
                                    BorderStroke(0.5.dp, if (mock) Color(0xFFFCA5A5) else Color(0xFFFFD452)),
                                    RoundedCornerShape(12.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(if (mock) Color(0xFFEF4444) else AttendanceColors.Teal))
                                Text(
                                    text = activePage.uppercase(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (mock) Color(0xFF991B1B) else AttendanceColors.Navy,
                                    letterSpacing = 0.8.sp
                                )
                                if (mock) {
                                    Text(
                                        text = "**",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFEF4444)
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = { hideHeaderBars = !hideHeaderBars },
                            shape = RoundedCornerShape(12.dp),
                            color = if (hideHeaderBars) AttendanceColors.Teal else Color.White,
                            border = BorderStroke(1.2.dp, if (hideHeaderBars) AttendanceColors.Teal else Color(0xFFDFE8EA)),
                            shadowElevation = 2.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (hideHeaderBars) "Tampilkan Header ⌄" else "Hide Bar ⌃",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hideHeaderBars) Color.White else AttendanceColors.Navy
                                )
                            }
                        }
                    }
                }

                // Baris 5 Tombol Shortcut Tab (Warna-warni icon, kartu bershadow, siluet dekoratif)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Shortcut("Masuk / Pulang", AttendanceGlyph.Enter, activePage == "Masuk / Pulang", iconColor = Color(0xFF0D9488), isMock = false) { openSection("Masuk / Pulang") }
                    Shortcut("Jadwal", AttendanceGlyph.Calendar, activePage == "Jadwal", iconColor = Color(0xFF2563EB), isMock = false) { openSection("Jadwal") }
                    Shortcut(
                        "Izin", AttendanceGlyph.Document, activePage == "Izin",
                        iconColor = Color(0xFFD97706), isMock = false,
                        enabled = leaveRequestEnabled,
                    ) { openSection("Izin") }
                    Shortcut("Report", AttendanceGlyph.Chart, activePage == "Report", iconColor = Color(0xFF7C3AED), isMock = false) { openSection("Report") }
                    Shortcut("Data record", AttendanceGlyph.Records, activePage == "Data record", iconColor = Color(0xFFE11D48), isMock = false) { openSection("Data record") }
                }

                if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = AttendanceColors.Teal)
                error?.takeIf(String::isNotBlank)?.let { Notice(it, true) }
                if (today == null && !loading && activePage == "Masuk / Pulang") Notice("Jadwal dan status belum tersedia. Tekan Refresh untuk memuat ulang.", false)

                // Render Halaman Aktif
                when (activePage) {
                    "Masuk / Pulang" -> {
                        AttendancePanel {
                            Column(Modifier.padding(vertical = 10.dp)) {
                                KpiMarqueePanel(
                                    internetAvailable = internetAvailable,
                                    gpsBusy = gpsBusy,
                                    gpsAccuracyMeters = gpsAccuracyMeters,
                                    radiusDistanceMeters = radiusDistanceMeters,
                                    today = today,
                                    selfieBitmap = selfieBitmap,
                                    onOpenSelfie = { showSelfie = true },
                                )
                            }
                        }
                        if (today?.isVisitMode == true) {
                            AttendancePanel {
                                VisitModeShareLocationCard(
                                    gpsLatitude = gpsLatitude,
                                    gpsLongitude = gpsLongitude,
                                    gpsAccuracyMeters = gpsAccuracyMeters,
                                    gpsBusy = gpsBusy,
                                    onRefreshGps = onCaptureGps,
                                    isLocationShared = isVisitLocationShared,
                                    visitNote = visitNoteText,
                                    onToggleShare = onToggleVisitShare,
                                    onNoteChanged = onVisitNoteChanged,
                                )
                            }
                        }
                        AttendancePanel(warm = true) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Shimmer animation for Ambil Selfie label
                                    val selfieShimmerTransition = rememberInfiniteTransition(label = "selfieShimmer")
                                    val selfieShimmerOffset by selfieShimmerTransition.animateFloat(
                                        initialValue = -200f,
                                        targetValue = 800f,
                                        animationSpec = infiniteRepeatable(
                                            animation = tween(durationMillis = 3000, easing = LinearEasing),
                                            repeatMode = RepeatMode.Restart
                                        ),
                                        label = "selfieShimmerOffset"
                                    )

                                    // Button Ambil Selfie
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .clickable(enabled = !loading) { showSelfie = true },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (hasSelfie) Color(0xFFE6F4EA) else Color(0xFFF1F8F6),
                                        border = BorderStroke(1.5.dp, if (hasSelfie) Color(0xFF34A853) else AttendanceColors.Teal.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(18.dp), if (hasSelfie) Color(0xFF137333) else AttendanceColors.Teal)
                                            Spacer(Modifier.width(6.dp))
                                            if (!hasSelfie) {
                                                Box {
                                                    // Base Teal text
                                                    Text(
                                                        "Ambil Selfie",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        color = AttendanceColors.Teal
                                                    )
                                                    // Orange shimmer overlay
                                                    Text(
                                                        "Ambil Selfie",
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 12.sp,
                                                        style = androidx.compose.ui.text.TextStyle(
                                                            brush = Brush.linearGradient(
                                                                colors = listOf(
                                                                    Color.Transparent,
                                                                    Color(0xFFFF9800).copy(alpha = 0.7f),
                                                                    Color(0xFFFFB74D).copy(alpha = 0.9f),
                                                                    Color(0xFFFF9800).copy(alpha = 0.7f),
                                                                    Color.Transparent
                                                                ),
                                                                start = androidx.compose.ui.geometry.Offset(selfieShimmerOffset, 0f),
                                                                end = androidx.compose.ui.geometry.Offset(selfieShimmerOffset + 200f, 0f)
                                                            )
                                                        )
                                                    )
                                                }
                                            } else {
                                                Text(
                                                    "Selfie Siap ✓",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = Color(0xFF137333)
                                                )
                                            }
                                        }
                                    }

                                    // Button Ambil GPS (shaking HANYA saat pembaharuan GPS ketika gpsAccuracyMeters sudah ada)
                                    val isUpdatingGps = gpsBusy && gpsAccuracyMeters != null
                                    val gpsShakeTransition = rememberInfiniteTransition(label = "gpsShake")
                                    val gpsShakeX by if (isUpdatingGps) {
                                        gpsShakeTransition.animateFloat(
                                            initialValue = -3.5f,
                                            targetValue = 3.5f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(durationMillis = 65, easing = LinearEasing),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "gpsShakeX"
                                        )
                                    } else {
                                        remember { mutableFloatStateOf(0f) }
                                    }
                                    val gpsIconRot by if (isUpdatingGps) {
                                        gpsShakeTransition.animateFloat(
                                            initialValue = -12f,
                                            targetValue = 12f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(durationMillis = 130, easing = LinearEasing),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "gpsIconRot"
                                        )
                                    } else {
                                        remember { mutableFloatStateOf(0f) }
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .offset(x = gpsShakeX.dp)
                                            .clickable(enabled = !loading) { onCaptureGps() },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (gpsBusy) Color(0xFFE0F2FE) else if (gpsAccuracyMeters != null) Color(0xFFE8F0FE) else Color(0xFFF4F7FA),
                                        border = BorderStroke(1.5.dp, if (gpsBusy) Color(0xFF0284C7) else if (gpsAccuracyMeters != null) Color(0xFF1A73E8) else AttendanceColors.Blue.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            AttendanceIcon(
                                                AttendanceGlyph.Gps,
                                                Modifier
                                                    .size(18.dp)
                                                    .graphicsLayer(rotationZ = gpsIconRot),
                                                if (gpsBusy) Color(0xFF0284C7) else if (gpsAccuracyMeters != null) Color(0xFF1A73E8) else AttendanceColors.Navy
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                if (gpsBusy) "Mencari GPS…" else if (gpsAccuracyMeters != null) "Perbarui GPS" else "Ambil GPS",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = if (gpsBusy) Color(0xFF0284C7) else if (gpsAccuracyMeters != null) Color(0xFF1A73E8) else AttendanceColors.Navy
                                            )
                                        }
                                    }
                                }
                                if (today?.policy?.allowQr == true) {
                                    TextButton(onClick = onScanQr, enabled = !loading, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                        AttendanceIcon(AttendanceGlyph.Qr, Modifier.size(18.dp), AttendanceColors.Blue)
                                        Spacer(Modifier.width(6.dp)); Text("Pindai QR Alternatif", fontSize = 12.sp)
                                    }
                                }
                                if (today?.overtimePolicy?.emergencyCheckinAvailable == true && today.dutyStatus == DutyStatus.OFF_DUTY) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (emergencyDutyChecked) Color(0xFFFFFBEB) else Color(0xFFF8FAFC),
                                        border = BorderStroke(1.dp, if (emergencyDutyChecked) Color(0xFFF59E0B) else Color(0xFFE2E8F0)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Switch(
                                                checked = emergencyDutyChecked,
                                                onCheckedChange = onToggleEmergencyDuty,
                                                enabled = !loading
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text("Check-in Penebalan / Darurat", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = AttendanceColors.Navy)
                                                Text("Hari Off / tanpa roster. Aktifkan bila bertugas atas perintah darurat PIC Client.", fontSize = 11.sp, color = AttendanceColors.Muted)
                                            }
                                        }
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AttendanceAction("MASUK", "Mulai bekerja", AttendanceGlyph.Enter,
                                        listOf(AttendanceColors.Teal, Color(0xFF37B3A9)), canCheckin, Modifier.weight(1f), onCheckin)
                                    AttendanceAction("PULANG", "Akhiri hari", AttendanceGlyph.Exit,
                                        listOf(AttendanceColors.Navy, AttendanceColors.Blue), canCheckout, Modifier.weight(1f), onCheckout)
                                }
                                if (!canCheckin && !canCheckout && today != null && !loading) {
                                    Text(when {
                                        !today.ready -> "Presensi belum siap. Periksa jadwal dan kebijakan Anda."
                                        today.dutyStatus == DutyStatus.SHIFT_CLOSED -> "Presensi hari ini sudah selesai."
                                        selectedMethod == "qr" && !hasQr -> "Pindai QR terlebih dahulu."
                                        today.policy.requireSelfie && !hasSelfie -> "Selfie wajib diambil sebelum mengirim."
                                        else -> "Periksa persyaratan presensi sebelum mengirim."
                                    }, style = MaterialTheme.typography.bodySmall, color = AttendanceColors.Muted)
                                }
                            }
                        }

                        // Break Time Event-Based Panel (Fase 3)
                        if (today?.breakStatus?.enabled == true) {
                            val brk = today.breakStatus
                            val canStartBreak = today.dutyStatus == DutyStatus.ON_DUTY && !brk.breakOpen && !brk.breakEnded && !loading && canBreakAction
                            val canEndBreak = today.dutyStatus == DutyStatus.ON_DUTY && brk.breakOpen && !loading && canBreakAction
                            AttendancePanel {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text("ISTIRAHAT KERJA (BREAK TIME)", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = AttendanceColors.Teal, letterSpacing = 0.5.sp)
                                            Text(brk.name?.ifBlank { null } ?: "Istirahat Event-Based", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                                        }
                                        val (badgeText, badgeBg, badgeFg) = when {
                                            brk.breakOpen -> Triple("SEDANG BREAK", Color(0xFFFEF3C7), Color(0xFFB45309))
                                            brk.breakEnded -> Triple("SELESAI", Color(0xFFECFDF5), Color(0xFF059669))
                                            else -> Triple("TERSEDIA", Color(0xFFE0F2FE), Color(0xFF0284C7))
                                        }
                                        Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                            Text(badgeText, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, color = badgeFg)
                                        }
                                    }
                                    val timeInfo = buildString {
                                        if (!brk.startTime.isNullOrBlank()) append("Mulai: ${brk.startTime}")
                                        if (!brk.endTime.isNullOrBlank()) append(" · Selesai: ${brk.endTime}")
                                        if (brk.minMinutes != null || brk.maxMinutes != null) {
                                            if (isNotEmpty()) append(" · ")
                                            append("Durasi ${brk.minMinutes ?: 0}-${brk.maxMinutes ?: 0} mnt")
                                        }
                                    }
                                    if (timeInfo.isNotBlank()) {
                                        Text(timeInfo, fontSize = 12.sp, color = AttendanceColors.Muted)
                                    }
                                    if (today.dutyStatus != DutyStatus.ON_DUTY) {
                                        Text("Check-in terlebih dahulu untuk mencatat istirahat.", fontSize = 11.5.sp, color = AttendanceColors.Muted)
                                    } else if (!brk.breakEnded) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Button(
                                                onClick = onBreakStart,
                                                enabled = canStartBreak,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                                                modifier = Modifier.weight(1f).height(42.dp),
                                            ) {
                                                Text("Mulai Istirahat", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                            }
                                            Button(
                                                onClick = onBreakEnd,
                                                enabled = canEndBreak,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Navy),
                                                modifier = Modifier.weight(1f).height(42.dp),
                                            ) {
                                                Text("Selesai Istirahat", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Quick cards untuk Guard Tour & Patroli Ops
                        if (availableSections.any { it.equals("Guard Tour", true) } || availableSections.any { it.equals("Patroli Ops", true) }) {
                            AttendancePanel {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("OPERASIONAL PATROLI LAPANGAN", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = AttendanceColors.Blue, letterSpacing = 0.5.sp)
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (availableSections.any { it.equals("Guard Tour", true) }) {
                                            Button(
                                                onClick = { openSection("Guard Tour") },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Navy),
                                                modifier = Modifier.weight(1f).height(42.dp),
                                            ) { Text("Guard Tour →", fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }
                                        }
                                        if (availableSections.any { it.equals("Patroli Ops", true) }) {
                                            Button(
                                                onClick = { openSection("Patroli Ops") },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                                                modifier = Modifier.weight(1f).height(42.dp),
                                            ) { Text("Patroli Ops →", fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }
                                        }
                                    }
                                    if (availableSections.any { it.equals("Komunikasi", true) }) {
                                        Button(
                                            onClick = { openSection("Komunikasi") },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Blue),
                                            modifier = Modifier.fillMaxWidth().height(42.dp),
                                        ) { Text("Komunikasi & Incident →", fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }
                                    }
                                }
                            }
                        } else if (availableSections.any { it.equals("Komunikasi", true) }) {
                            AttendancePanel {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("KOMUNIKASI OPERASIONAL", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = AttendanceColors.Blue, letterSpacing = 0.5.sp)
                                    Text("Chat tim, topik diskusi, pengumuman, dan pelaporan kejadian.", fontSize = 12.sp, color = AttendanceColors.Muted)
                                    Button(
                                        onClick = { openSection("Komunikasi") },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Blue),
                                        modifier = Modifier.fillMaxWidth().height(42.dp),
                                    ) { Text("Buka Komunikasi & Incident →", fontWeight = FontWeight.Bold, fontSize = 12.5.sp) }
                                }
                            }
                        }

                        // Modul Otorisasi Komandan Regu (Danru) jika user memiliki mandat
                        if (availableSections.any { it.equals("Persetujuan Tim", true) }) {
                            AttendancePanel {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFFE0E7FF)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(18.dp), Color(0xFF3730A3))
                                            }
                                            Column {
                                                Text(
                                                    "KOMANDAN REGU (DANRU)",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF4338CA),
                                                    letterSpacing = 0.5.sp
                                                )
                                                Text(
                                                    "Persetujuan Anggota Regu",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AttendanceColors.Navy
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFFEEF2FF),
                                            border = BorderStroke(1.dp, Color(0xFFC7D2FE))
                                        ) {
                                            Text(
                                                "MANDAT AKTIF",
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF3730A3)
                                            )
                                        }
                                    }
                                    Text(
                                        "Tinjau izin tidak hadir, atur pengganti, dan otorisasi permohonan dinas anggota regu pada penempatan ini.",
                                        fontSize = 12.sp,
                                        color = AttendanceColors.Muted,
                                        lineHeight = 16.sp
                                    )
                                    Button(
                                        onClick = { openSection("Persetujuan Tim") },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3730A3)),
                                        modifier = Modifier.fillMaxWidth().height(42.dp)
                                    ) {
                                        Text("Buka Persetujuan Tim →", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }

                        // Modul Tukar Jaga / Shift Swap Operasional
                        if (availableSections.any { it.equals("Tukar Tugas", true) || it.equals("Tukar Jaga", true) }) {
                            val isDanruUser = availableSections.any { it.equals("Persetujuan Tim", true) }
                            AttendancePanel {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(Color(0xFFF3E8FD)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(18.dp), Color(0xFF7C3AED))
                                            }
                                            Column {
                                                Text(
                                                    "OPERASIONAL SITE",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF7C3AED),
                                                    letterSpacing = 0.5.sp
                                                )
                                                Text(
                                                    if (isDanruUser) "Persetujuan & Tukar Dinas" else "Tukar Tugas & Shift Dinas",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = AttendanceColors.Navy
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFFFAF5FF),
                                            border = BorderStroke(1.dp, Color(0xFFE9D5FF))
                                        ) {
                                            Text(
                                                if (isDanruUser) "MANDAT DANRU" else "TUKAR TUGAS",
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF7C3AED)
                                            )
                                        }
                                    }
                                    Text(
                                        if (isDanruUser) "Tinjau permohonan tukar dinas anggota regu dan kelola pertukaran jadwal penempatan site." else "Pertukaran jadwal dinas antar-rekan satu penempatan site. Memerlukan persetujuan rekan dinas dan otoritas Danru.",
                                        fontSize = 12.sp,
                                        color = AttendanceColors.Muted,
                                        lineHeight = 16.sp
                                    )
                                    Button(
                                        onClick = { openSection("Tukar Tugas") },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                                        modifier = Modifier.fillMaxWidth().height(42.dp)
                                    ) {
                                        Text(if (isDanruUser) "Kelola & Keputusan Danru →" else "Kelola & Ajukan Tukar Tugas →", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                    "Antrean" -> AntreanPage(accountReference = accountReference, onNavigate = { openSection(it) })
                    "Jadwal" -> JadwalNotifPage(today = today, accountReference = accountReference, initialSubTab = activeSubTab.ifBlank { "schedule" })
                    "Izin" -> IzinPage(
                        accountReference = accountReference,
                        initialSubTab = activeSubTab.ifBlank { "form_izin" },
                        leaveRequestEnabled = leaveRequestEnabled,
                        leaveDisabledReason = leaveDisabledReason,
                        bulkRegularizationEnabled = bulkRegularizationEnabled,
                        allowedLeaveTypes = allowedLeaveTypes,
                        today = today,
                    )
                    "Lembur" -> IzinPage(
                        accountReference = accountReference,
                        initialSubTab = "lembur",
                        leaveRequestEnabled = leaveRequestEnabled,
                        leaveDisabledReason = leaveDisabledReason,
                        bulkRegularizationEnabled = bulkRegularizationEnabled,
                        allowedLeaveTypes = allowedLeaveTypes,
                        today = today,
                    )
                    "Koreksi" -> KoreksiPage(
                        accountReference = accountReference,
                        bulkRegularizationEnabled = bulkRegularizationEnabled,
                        today = today,
                    )
                    "Gaji" -> GajiPage(accountReference = accountReference)
                    "Tukar Tugas" -> ShiftSwapPage(accountReference = accountReference)
                    "Persetujuan Tim" -> TeamApprovalsPage(accountReference = accountReference, today = today)
                    "Guard Tour" -> GuardTourPage(
                        accountReference = accountReference,
                        today = today,
                        canSetupRequest = canGuardTourSetup,
                        gpsLat = gpsLatitude,
                        gpsLng = gpsLongitude,
                        gpsAccuracy = gpsAccuracyMeters,
                        onRequestGps = onCaptureGps,
                        officerName = displayName,
                    )
                    "Patroli Ops" -> PatrolOpsPage(
                        accountReference = accountReference,
                        today = today,
                        gpsLat = gpsLatitude,
                        gpsLng = gpsLongitude,
                        gpsAccuracy = gpsAccuracyMeters,
                        onRequestGps = onCaptureGps,
                    )
                    "Komunikasi" -> CommunicationPage(
                        accountReference = accountReference,
                        canChat = commChatEnabled,
                        canAnnouncement = commAnnouncementEnabled,
                        canIncident = commIncidentEnabled,
                    )
                    "Data record", "data record" -> DataRecordPage(
                        today = today,
                        selfieBitmap = selfieBitmap,
                        accountReference = accountReference,
                        receipt = receipt,
                        onTakeSelfie = { showSelfie = true },
                        initialSubTab = activeSubTab.ifBlank { "profile" },
                        displayName = displayName,
                        jobTitle = resolvedJobTitle,
                    )
                    "Report" -> ReportPage(
                        today = today,
                        receipt = receipt,
                        accountReference = accountReference,
                        onRefresh = onRefresh,
                        onOpenAntrean = { openSection("antrean") },
                        initialSubTab = activeSubTab.ifBlank { "laporan" }
                    )
                    "Notifikasi" -> JadwalNotifPage(today = today, accountReference = accountReference, initialSubTab = "info_update")
                    else -> {
                        AttendancePanel {
                            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(activePage, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AttendanceColors.Navy)
                                Spacer(Modifier.height(6.dp))
                                Text("Halaman sedang dipersiapkan.", fontSize = 12.sp, color = AttendanceColors.Muted)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("PT. GROUP MITRA INDONESIA", fontSize = 8.sp, letterSpacing = 1.sp, color = AttendanceColors.Muted)
                    Text("HUMAN CAPITAL\nFOR A BETTER TOMORROW", fontSize = 8.sp, lineHeight = 12.sp,
                        textAlign = TextAlign.End, color = AttendanceColors.Muted)
                }
            }

            // FLOATING BOTTOM NAV BAR
            val navPages = buildList {
                add("Masuk / Pulang")
                add("Jadwal")
                if (leaveRequestEnabled) add("Izin")
                add("Report")
                add("Data record")
            }
            val currentNavIndex = navPages.indexOf(activePage)
            if (currentNavIndex >= 0) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                        .clip(RoundedCornerShape(40.dp))
                        .background(AttendanceColors.Navy.copy(alpha = 0.7f)) // 30% transparent navy (70% opacity)
                        .border(1.dp, AttendanceColors.Teal.copy(alpha = 0.5f), RoundedCornerShape(40.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (currentNavIndex > 0) {
                            FloatingNavAction("Previous", true) { activePage = navPages[currentNavIndex - 1] }
                        }
                        FloatingNavAction("Home", false, isSelected = (currentNavIndex == 0)) { activePage = "Masuk / Pulang" }
                        if (currentNavIndex < navPages.size - 1) {
                            FloatingNavAction("Next", false) { activePage = navPages[currentNavIndex + 1] }
                        }
                    }
                }
            } else {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 24.dp)
                        .clip(RoundedCornerShape(40.dp))
                        .background(AttendanceColors.Navy.copy(alpha = 0.85f))
                        .border(1.dp, AttendanceColors.Teal.copy(alpha = 0.5f), RoundedCornerShape(40.dp))
                        .clickable { activePage = "Masuk / Pulang" }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AttendanceIcon(AttendanceGlyph.Enter, Modifier.size(16.dp), Color.White)
                        Text("Kembali ke Beranda", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }

            // FLOATING ATTENDANCE SUCCESS ALERT (Animasi Cek In / Cek Out Berhasil)
            FloatingAttendanceSuccessAlert(
                state = successAlertData,
                onDismiss = { successAlertData = null },
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp, start = 14.dp, end = 14.dp)
            )
        }
        mockTitle?.let { title -> AlertDialog(onDismissRequest = { mockTitle = null },
            title = { Text("$title • Mock") },
            text = { Text("Tampilan contoh. Fitur ini belum tersambung dan tidak menyimpan atau mengirim data.") },
            confirmButton = { TextButton(onClick = { mockTitle = null }) { Text("Mengerti") } }) }
        if (showMenu && !isAwamMode) IosNavigationModal(
            availableSections = availableSections,
            isAwamMode = false,
            onToggleAwamMode = toggleAwamMode,
            onDismiss = { showMenu = false },
            onSelectSection = { openSection(it) }
        )
        if (showWorkingLogoutBlocked) AlertDialog(
            onDismissRequest = { showWorkingLogoutBlocked = false },
            title = { Text("Tidak Dapat Keluar") },
            text = { Text("Anda sedang dalam jam kerja aktif (sudah check-in). Selesaikan presensi pulang (check-out) terlebih dahulu sebelum dapat keluar dari aplikasi.") },
            confirmButton = { TextButton(onClick = { showWorkingLogoutBlocked = false }) { Text("Mengerti") } })
        if (showLogout) AlertDialog(onDismissRequest = { showLogout = false }, title = { Text("Keluar dari akun?") },
            text = { Text("Gunakan Keluar untuk mengakhiri sesi pada perangkat ini.") },
            dismissButton = { TextButton(onClick = { showLogout = false }) { Text("Batal") } },
            confirmButton = { TextButton(onClick = { showLogout = false; onLogout() }) { Text("Keluar") } })
        if (showSelfie) ModernSelfieModal(
            hasSelfie = hasSelfie,
            selfieBitmap = selfieBitmap,
            today = today,
            displayName = displayName,
            deviceTime = deviceTime,
            gpsLatitude = gpsLatitude,
            gpsLongitude = gpsLongitude,
            gpsAccuracyMeters = gpsAccuracyMeters,
            radiusDistanceMeters = radiusDistanceMeters,
            loading = loading,
            onDismiss = { showSelfie = false },
            onTakeSelfie = onSelfie,
        )
        if (showLogisticsModal) LogisticsReportModal(
            accountReference = accountReference,
            onDismiss = { showLogisticsModal = false }
        )
    }
}

@Composable
private fun AttendanceHeaderGrid(
    displayName: String,
    jobTitle: String = "",
    profilePhotoContent: @Composable () -> Unit,
    today: AttendanceTodayContext?,
    deviceTime: String,
    onMenu: () -> Unit,
    onMenuDoubleClick: () -> Unit = {},
    onNotifications: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp)) {
        // Keep the same right column across all rows; reserve enough room for the clock.
        val sideWidth = maxOf(104.dp, maxWidth * .2f)
        val actionWidth = maxOf(48.dp, (maxWidth - sideWidth) / 4)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp).heightIn(min = 76.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp, Alignment.CenterVertically)) {
                    Text("ATTANDANCE : ${today?.site?.name?.takeIf { it.isNotBlank() } ?: "Project belum tersedia"}",
                        color = Color(0xFFE7C575), fontWeight = FontWeight.Bold,
                        fontSize = 11.sp, letterSpacing = 1.sp)
                    Text(displayName.ifBlank { "Pengguna HRIS" }, color = Color.White,
                        fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.semantics { heading() })
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFF1F5F9).copy(alpha = 0.92f),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = jobTitle.takeIf { it.isNotBlank() && it != "-" } ?: "Security Officer",
                            color = AttendanceColors.Navy,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(Modifier.width(sideWidth), contentAlignment = Alignment.Center) {
                    profilePhotoContent()
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Tetap fokus, bekerja aman, dan selesaikan tugas terbaikmu.",
                    modifier = Modifier.weight(1f).padding(end = 8.dp).basicMarquee(iterations = Int.MAX_VALUE, velocity = 20.dp),
                    maxLines = 1, softWrap = false, color = Color(0xFFCFDFE9), fontSize = 14.sp, lineHeight = 22.sp)
                Text(deviceTime, modifier = Modifier.width(sideWidth), textAlign = TextAlign.Center,
                    color = Color(0xFF9EEBCC), fontSize = 16.sp, lineHeight = 20.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Text("Jadwal hari ini", color = Color(0xFFE7C575),
                            fontSize = 14.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, softWrap = false)
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            AttendanceIcon(AttendanceGlyph.Clock, Modifier.size(14.dp), Color(0xFFCFDFE9))
                            val start = today?.shift?.startTime?.take(5)?.replace(':', '.') ?: "—"
                            val end = today?.shift?.endTime?.take(5)?.replace(':', '.') ?: "—"
                            Text("$start - $end", modifier = Modifier.weight(1f)
                                .basicMarquee(iterations = Int.MAX_VALUE),
                                color = Color(0xFFCFDFE9), fontSize = 11.sp, lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
                        }
                    }
                    Box(Modifier.width(actionWidth), contentAlignment = Alignment.Center) {
                        RoundAction(AttendanceGlyph.Apps, "Layanan pegawai", onDark = true,
                            startPadding = 0.dp, onDoubleClick = onMenuDoubleClick, action = onMenu)
                    }
                    Box(Modifier.width(actionWidth), contentAlignment = Alignment.Center) {
                        RoundAction(AttendanceGlyph.Bell, "Notifikasi", onDark = true,
                            startPadding = 0.dp, action = onNotifications)
                    }
                }
                Box(Modifier.width(sideWidth), contentAlignment = Alignment.Center) {
                    val duty = today?.dutyStatus
                    val badgeBg = when (duty) {
                        DutyStatus.ON_DUTY -> Color(0xFF065F46).copy(alpha = 0.75f)
                        DutyStatus.OFF_DUTY -> Color(0xFF78350F).copy(alpha = 0.65f)
                        DutyStatus.SHIFT_CLOSED -> Color(0xFF312E81).copy(alpha = 0.65f)
                        null -> Color.White.copy(alpha = 0.1f)
                    }
                    val badgeBorder = when (duty) {
                        DutyStatus.ON_DUTY -> Color(0xFF34D399).copy(alpha = 0.8f)
                        DutyStatus.OFF_DUTY -> Color(0xFFF59E0B).copy(alpha = 0.65f)
                        DutyStatus.SHIFT_CLOSED -> Color(0xFF818CF8).copy(alpha = 0.65f)
                        null -> Color.White.copy(alpha = 0.2f)
                    }
                    val dotColor = when (duty) {
                        DutyStatus.ON_DUTY -> Color(0xFF34D399) // Hijau menyala tanda berhasil
                        DutyStatus.OFF_DUTY -> Color(0xFFFBBF24) // Amber hangat
                        DutyStatus.SHIFT_CLOSED -> Color(0xFFA5B4FC)
                        null -> Color(0xFF94A3B8)
                    }
                    val labelColor = when (duty) {
                        DutyStatus.ON_DUTY -> Color(0xFF6EE7B7) // Teks On Duty hijau terang tanda berhasil
                        DutyStatus.OFF_DUTY -> Color(0xFFFFE3A5) // Teks Off Duty warna amber
                        DutyStatus.SHIFT_CLOSED -> Color(0xFFC7D2FE)
                        null -> Color(0xFFCBD5E1)
                    }
                    val labelText = when (duty) {
                        DutyStatus.ON_DUTY -> "ON Duty"
                        DutyStatus.OFF_DUTY -> "OFF Duty"
                        DutyStatus.SHIFT_CLOSED -> "Selesai"
                        null -> "Belum tersedia"
                    }

                    Surface(
                        shape = CircleShape,
                        color = badgeBg,
                        border = BorderStroke(1.dp, badgeBorder),
                        shadowElevation = if (duty == DutyStatus.ON_DUTY) 3.dp else 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = labelText,
                                color = labelColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AttendancePanel(warm: Boolean = false, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
        color = if (warm) AttendanceColors.Paper.copy(alpha = .96f) else Color.White.copy(alpha = .9f),
        border = BorderStroke(1.dp, Color.White), shadowElevation = 3.dp, content = content)
}


@Composable
private fun RoundAction(
    icon: AttendanceGlyph,
    label: String,
    onDark: Boolean = false,
    startPadding: androidx.compose.ui.unit.Dp = 6.dp,
    onDoubleClick: (() -> Unit)? = null,
    action: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var clickJob by remember { mutableStateOf<Job?>(null) }
    var lastClickTime by remember { mutableLongStateOf(0L) }
    IconButton(
        onClick = {
            val now = System.currentTimeMillis()
            if (onDoubleClick != null) {
                if (now - lastClickTime < 450L) {
                    clickJob?.cancel()
                    lastClickTime = 0L
                    onDoubleClick()
                } else {
                    lastClickTime = now
                    clickJob?.cancel()
                    clickJob = coroutineScope.launch {
                        delay(350L)
                        action()
                    }
                }
            } else {
                action()
            }
        },
        modifier = Modifier.padding(start = startPadding).size(48.dp)
            .background(if (onDark) Color.White.copy(alpha = .12f) else AttendanceColors.Teal.copy(alpha = .08f), CircleShape)
            .clip(CircleShape)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Box(Modifier.semantics { contentDescription = label }) {
                AttendanceIcon(icon, Modifier.size(22.dp), if (onDark) Color.White else AttendanceColors.Navy)
            }
        }
    }
}

@Composable
private fun RowScope.Shortcut(
    label: String,
    icon: AttendanceGlyph,
    selected: Boolean,
    iconColor: Color,
    isMock: Boolean = false,
    enabled: Boolean = true,
    action: () -> Unit
) {
    Surface(
        onClick = action,
        enabled = enabled,
        modifier = Modifier
            .weight(1f)
            .height(58.dp)
            .semantics {
                contentDescription = when {
                    !enabled -> "$label tidak tersedia"
                    isMock -> "$label (Mock)"
                    else -> label
                }
            },
        shape = RoundedCornerShape(16.dp),
        color = if (enabled) Color.White.copy(alpha = 0.95f) else Color(0xFFE2E8F0),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (enabled && selected) iconColor else Color(0xFFCBD5E1)
        ),
        shadowElevation = if (enabled && selected) 6.dp else 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp))
        ) {
            // Siluet transparan sebagai dekorasi kartu 5 tab (watermark icon di latar belakang)
            AttendanceIcon(
                icon = icon,
                modifier = Modifier
                    .size(46.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 10.dp, y = 12.dp)
                    .graphicsLayer(alpha = if (selected) 0.18f else 0.10f),
                tint = if (enabled) iconColor else AttendanceColors.Muted
            )

            // Icon utama yang diwarnai warna-warni
            AttendanceIcon(
                icon = icon,
                modifier = Modifier
                    .size(26.dp)
                    .align(Alignment.Center),
                tint = if (enabled) iconColor else AttendanceColors.Muted
            )

            // Indikator aktif elegan di bagian bawah kartu saat tab dipilih
            if (selected && enabled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 3.5.dp)
                        .width(18.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(iconColor)
                )
            }

            if (isMock) {
                Text(
                    "**",
                    color = Color(0xFFEF4444),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun KpiMarqueePanel(
    internetAvailable: Boolean,
    gpsBusy: Boolean,
    gpsAccuracyMeters: Float?,
    radiusDistanceMeters: Float?,
    today: AttendanceTodayContext?,
    selfieBitmap: Bitmap? = null,
    onOpenSelfie: () -> Unit = {},
) {
    val scrollState = rememberScrollState()
    var isInteracting by remember { mutableStateOf(false) }
    var lastInteractionEpochMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isInteracting) {
        while (true) {
            val now = System.currentTimeMillis()
            val timeSinceTouch = now - lastInteractionEpochMs
            if (!isInteracting && (lastInteractionEpochMs == 0L || timeSinceTouch >= 5000L)) {
                if (scrollState.maxValue > 0) {
                    val halfMax = scrollState.maxValue / 2
                    if (halfMax > 0 && scrollState.value >= halfMax) {
                        scrollState.scrollTo(scrollState.value - halfMax)
                    } else {
                        scrollState.scrollBy(0.65f)
                    }
                }
                delay(16L)
            } else {
                delay(100L)
            }
        }
    }

    val radius = today?.site?.radiusMeters
    val withinRadius = radiusDistanceMeters != null && radius != null && radiusDistanceMeters <= radius

    val methodLabel = when {
        today?.policy?.requireSelfie == true -> "GPS + Selfie"
        today?.policy?.allowQr == true && today.policy.allowGps -> "GPS / QR"
        today?.policy?.allowQr == true -> "Pindai QR"
        today?.policy?.allowGps == true -> "Lokasi GPS"
        else -> "Sesuai Jadwal"
    }
    val methodDetail = when {
        today?.policy?.requireSelfie == true -> "Wajib foto selfie"
        today?.policy?.allowQr == true -> "Validasi QR Code"
        else -> "Radius divalidasi server"
    }
    val methodGlyph = if (today?.policy?.requireSelfie == true) AttendanceGlyph.Camera
        else if (today?.policy?.allowQr == true) AttendanceGlyph.Qr
        else AttendanceGlyph.Pin

    val gpsStatus = if (gpsAccuracyMeters != null) "Aktif" else if (gpsBusy) "Mencari…" else "Belum aktif"
    val gpsDetail = gpsAccuracyMeters?.let { "Akurasi ±${kotlin.math.ceil(it.toDouble()).toInt()} m" }
        ?: if (gpsBusy) "Mentriger auto GPS…" else "Lokasi perangkat"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isInteracting = true
                    lastInteractionEpochMs = System.currentTimeMillis()
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.any { it.pressed }) {
                            lastInteractionEpochMs = System.currentTimeMillis()
                        }
                    } while (event.changes.any { it.pressed })
                    lastInteractionEpochMs = System.currentTimeMillis()
                    isInteracting = false
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            repeat(2) {
                MetricTile(
                    label = "Internet",
                    value = if (internetAvailable) "Online" else "Offline",
                    detail = if (internetAvailable) "Koneksi stabil" else "Tidak terhubung",
                    icon = AttendanceGlyph.Wifi,
                    tint = AttendanceColors.Blue,
                    modifier = Modifier.width(160.dp),
                )
                MetricTile(
                    label = "GPS",
                    value = gpsStatus,
                    detail = gpsDetail,
                    icon = AttendanceGlyph.Gps,
                    tint = AttendanceColors.Teal,
                    modifier = Modifier.width(160.dp),
                )
                MetricTile(
                    label = "Radius",
                    value = when {
                        radiusDistanceMeters == null -> "Belum dicek"
                        withinRadius -> "Dalam radius"
                        else -> "Di luar radius"
                    },
                    detail = when {
                        radiusDistanceMeters != null && radius != null ->
                            "Jarak ${kotlin.math.ceil(radiusDistanceMeters.toDouble()).toInt()} m · batas ${radius.toInt()} m"
                        radius != null -> "Batas Site ${radius.toInt()} m"
                        else -> "Data Site belum tersedia"
                    },
                    icon = AttendanceGlyph.Pin,
                    tint = AttendanceColors.Gold,
                    modifier = Modifier.width(160.dp),
                )
                MetricTile(
                    label = "Ready",
                    value = if (today?.ready == true) "Siap absen" else "Belum siap",
                    detail = if (today == null) "Menunggu API" else "Status dari server",
                    icon = AttendanceGlyph.Shield,
                    tint = AttendanceColors.Teal,
                    modifier = Modifier.width(160.dp),
                )
                MetricTile(
                    label = "Metode Absen",
                    value = methodLabel,
                    detail = methodDetail,
                    icon = methodGlyph,
                    tint = AttendanceColors.Navy,
                    modifier = Modifier.width(160.dp),
                )
                if (selfieBitmap != null) {
                    MetricTileWithPhoto(
                        bitmap = selfieBitmap,
                        tint = AttendanceColors.Teal,
                        modifier = Modifier.width(160.dp),
                        onClick = onOpenSelfie,
                    )
                } else {
                    MetricTile(
                        label = "Foto Selfie",
                        value = "Belum ada foto",
                        detail = if (today?.policy?.requireSelfie == true) "Wajib ambil foto" else "Ketuk untuk selfie",
                        icon = AttendanceGlyph.Camera,
                        tint = AttendanceColors.Teal,
                        modifier = Modifier.width(160.dp),
                        onClick = onOpenSelfie,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    detail: String,
    icon: AttendanceGlyph,
    tint: Color,
    modifier: Modifier,
    onClick: (() -> Unit)? = null
) {
    val tileModifier = if (onClick != null) modifier.clickable { onClick() } else modifier
    Surface(
        tileModifier.height(88.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = .92f),
        border = BorderStroke(3.dp, tint.copy(alpha = .35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Row 1: Icon dan label field berdampingan 1 row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AttendanceIcon(icon, Modifier.size(18.dp), tint)
                Text(
                    label,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AttendanceColors.Muted,
                    maxLines = 1
                )
            }
            // Value
            Text(
                value,
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0F172A),
                maxLines = 1
            )
            // Alert/info (+1px bold)
            if (detail.isNotBlank()) {
                Text(
                    detail,
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF475569),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun MetricTileWithPhoto(
    bitmap: Bitmap,
    tint: Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.height(88.dp).clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.95f),
        border = BorderStroke(3.dp, tint.copy(alpha = .45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Foto Selfie",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(0.75f)
                    .clip(RoundedCornerShape(9.dp)),
                contentScale = ContentScale.Crop
            )
            Text(
                "Sudah foto",
                color = Color.Black,
                fontSize = 10.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ModernSelfieModal(
    hasSelfie: Boolean,
    selfieBitmap: Bitmap?,
    today: AttendanceTodayContext?,
    displayName: String,
    deviceTime: String,
    gpsLatitude: Double?,
    gpsLongitude: Double?,
    gpsAccuracyMeters: Float?,
    radiusDistanceMeters: Float?,
    loading: Boolean,
    onDismiss: () -> Unit,
    onTakeSelfie: () -> Unit
) {
    var isRecorded by remember { mutableStateOf(false) }
    var showMapStage by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        containerColor = Color(0xFFF8FAFC),
        tonalElevation = 6.dp,
        title = null,
        confirmButton = {},
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // iOS-Style Top Grabber
                Box(
                    modifier = Modifier
                        .size(38.dp, 5.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFCBD5E1))
                )

                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE6F4EA)),
                            contentAlignment = Alignment.Center
                        ) {
                            AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(22.dp), Color(0xFF137333))
                        }
                        Column {
                            Text(
                                "Verifikasi Selfie",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                if (today?.policy?.requireSelfie == true) "Wajib Presensi · Bukti Wajah" else "Presensi Visual Mandiri",
                                fontSize = 11.5.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFE2E8F0),
                        modifier = Modifier
                            .size(30.dp)
                            .clickable { onDismiss() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("✕", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
                        }
                    }
                }

                // Segmented Toggle: Selfie | Peta Lokasi (1 paket syarat kehadiran)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFE2E8F0).copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                ) {
                    Row(Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(false to "Selfie", true to "Peta Lokasi").forEach { (isMapTab, label) ->
                            val selected = showMapStage == isMapTab
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { showMapStage = isMapTab },
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) AttendanceColors.Navy else Color.Transparent,
                            ) {
                                Text(
                                    text = label,
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    textAlign = TextAlign.Center,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Color.White else AttendanceColors.Muted,
                                )
                            }
                        }
                    }
                }

                // Viewfinder / Photo / Map Stage (sama ukuran 230.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp)
                        .then(
                            if (!showMapStage && selfieBitmap == null) Modifier.clickable(enabled = !loading) { onTakeSelfie() }
                            else Modifier
                        ),
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0F172A),
                    border = BorderStroke(
                        1.5.dp,
                        if (showMapStage) AttendanceColors.Blue.copy(alpha = 0.45f)
                        else if (selfieBitmap != null) AttendanceColors.Teal else Color(0xFFCBD5E1)
                    )
                ) {
                    Box(Modifier.fillMaxSize()) {
                        if (showMapStage) {
                            val site = today?.site
                            val radius = site?.radiusMeters
                            val isVisit = today?.isVisitMode == true
                            val withinRadius = isVisit || (radiusDistanceMeters != null && radius != null && radiusDistanceMeters <= radius)
                            val badgeColor = when {
                                isVisit -> Color(0xFF0284C7)
                                gpsLatitude == null || gpsLongitude == null -> Color(0xFF64748B)
                                withinRadius -> Color(0xFF10B981)
                                else -> Color(0xFFEF4444)
                            }
                            val statusText = when {
                                isVisit -> "Kunjungan Klien"
                                gpsLatitude == null || gpsLongitude == null -> "GPS Belum Tersedia"
                                withinRadius -> "Dalam Radius"
                                else -> "Di Luar Radius"
                            }
                            val distText = when {
                                isVisit -> site?.name ?: "Lokasi Kunjungan"
                                radiusDistanceMeters != null && radius != null ->
                                    "${kotlin.math.ceil(radiusDistanceMeters.toDouble()).toInt()} m / ${radius.toInt()} m"
                                radius != null -> "Batas ${radius.toInt()} m"
                                else -> site?.name ?: "Lokasi Site"
                            }
                            AttendanceLeafletMap(
                                gpsLatitude = gpsLatitude,
                                gpsLongitude = gpsLongitude,
                                gpsAccuracyMeters = gpsAccuracyMeters,
                                siteLatitude = site?.lat,
                                siteLongitude = site?.lng,
                                siteName = site?.name,
                                radiusMeters = radius,
                                withinRadius = withinRadius,
                                isVisitMode = isVisit,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF0F172A).copy(alpha = 0.82f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(badgeColor),
                                    )
                                    Text(
                                        text = "$statusText · $distText",
                                        color = Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        } else if (selfieBitmap != null) {
                            Image(
                                bitmap = selfieBitmap.asImageBitmap(),
                                contentDescription = "Pratinjau Selfie",
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(20.dp)),
                                contentScale = ContentScale.Crop
                            )
                            // Vignette Gradients
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Black.copy(alpha = 0.55f),
                                                Color.Transparent,
                                                Color.Black.copy(alpha = 0.75f)
                                            )
                                        )
                                    )
                            )
                            // Top Tag Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.55f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(
                                            Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF22C55E))
                                        )
                                        Text(
                                            "Siap Dikirim",
                                            color = Color.White,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.Black.copy(alpha = 0.55f)
                                ) {
                                    Text(
                                        "EXIF / Geo-tagged",
                                        color = Color(0xFFE2E8F0),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            // Bottom Watermark
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            ) {
                                Text(
                                    displayName,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "$deviceTime WIB · Biometrik Terverifikasi",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.sp
                                )
                            }
                        } else {
                            // Empty State: Camera Viewfinder — tap to open camera
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFF1F5F9)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(16.dp)
                                ) {
                                    // Camera viewfinder bracket corners
                                    Box(
                                        modifier = Modifier.size(100.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        // Corner brackets
                                        Canvas(Modifier.fillMaxSize()) {
                                            val strokeW = 3.dp.toPx()
                                            val cornerLen = 18.dp.toPx()
                                            val bracketColor = androidx.compose.ui.graphics.Color(0xFF94A3B8)
                                            // Top-left
                                            drawLine(bracketColor, Offset(0f, 0f), Offset(cornerLen, 0f), strokeW)
                                            drawLine(bracketColor, Offset(0f, 0f), Offset(0f, cornerLen), strokeW)
                                            // Top-right
                                            drawLine(bracketColor, Offset(size.width, 0f), Offset(size.width - cornerLen, 0f), strokeW)
                                            drawLine(bracketColor, Offset(size.width, 0f), Offset(size.width, cornerLen), strokeW)
                                            // Bottom-left
                                            drawLine(bracketColor, Offset(0f, size.height), Offset(cornerLen, size.height), strokeW)
                                            drawLine(bracketColor, Offset(0f, size.height), Offset(0f, size.height - cornerLen), strokeW)
                                            // Bottom-right
                                            drawLine(bracketColor, Offset(size.width, size.height), Offset(size.width - cornerLen, size.height), strokeW)
                                            drawLine(bracketColor, Offset(size.width, size.height), Offset(size.width, size.height - cornerLen), strokeW)
                                        }
                                        // Camera icon in center
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFE2E8F0)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AttendanceIcon(
                                                AttendanceGlyph.Camera,
                                                Modifier.size(28.dp),
                                                AttendanceColors.Navy
                                            )
                                        }
                                    }
                                    Text(
                                        "Ketuk untuk Buka Kamera",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = Color(0xFF1E293B)
                                    )
                                    Text(
                                        "Posisikan wajah di tengah dan pastikan pencahayaan cukup untuk verifikasi kehadiran.",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFF64748B),
                                        textAlign = TextAlign.Center,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                    }
                }

                // Arsipkan Selfie Toggle Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isRecorded) Color(0xFFF0FDF4) else Color.White,
                    border = BorderStroke(1.dp, if (isRecorded) Color(0xFF86EFAC) else Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isRecorded = !isRecorded }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isRecorded) Color(0xFFDCFCE7) else Color(0xFFF1F5F9)),
                            contentAlignment = Alignment.Center
                        ) {
                            AttendanceIcon(
                                AttendanceGlyph.Records,
                                Modifier.size(20.dp),
                                if (isRecorded) Color(0xFF16A34A) else Color(0xFF64748B)
                            )
                        }
                        Text(
                            "Arsipkan Selfie",
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color(0xFF0F172A)
                        )
                        // Toggle Badge
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isRecorded) Color(0xFF16A34A) else Color(0xFFF1F5F9),
                            border = BorderStroke(1.5.dp, if (isRecorded) Color(0xFF16A34A) else Color(0xFFCBD5E1)),
                            modifier = Modifier.padding(start = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isRecorded) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                    )
                                }
                                Text(
                                    "Save",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isRecorded) Color.White else Color(0xFF64748B)
                                )
                            }
                        }
                    }
                }

                // Action Buttons: context-dependent
                if (selfieBitmap != null) {
                    // Photo captured: show "Ambil Ulang" and "OK" buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onTakeSelfie,
                            enabled = !loading,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFE2E8F0),
                                contentColor = Color(0xFF1E293B)
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(0.75f)
                                .height(46.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(16.dp), Color(0xFF475569))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    "Ambil Ulang",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1.25f)
                                .height(46.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    "✓",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "OK",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                } else {
                    // No photo yet: show "Ambil Foto" capture button
                    Button(
                        onClick = onTakeSelfie,
                        enabled = !loading,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(18.dp), Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Ambil Foto",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    )
}

private data class IosMenuConfig(
    val icon: AttendanceGlyph,
    val iconBg: Color,
    val iconTint: Color,
    val desc: String
)

internal val AWAM_BUTTON_HEIGHT = 72.dp
internal val AWAM_HEADER_HEIGHT = AWAM_BUTTON_HEIGHT * 2 // 144.dp

internal data class AwamButtonItem(
    val sectionName: String,
    val title: String,
    val subtitle: String,
    val icon: AttendanceGlyph,
    val gradientColors: List<Color>,
    val enabled: Boolean = true,
    val isExit: Boolean = false,
    val isPrimary: Boolean = false,
)

internal fun buildAwamDashboardItems(
    isWorking: Boolean,
    isShiftClosed: Boolean = false,
): List<AwamButtonItem> {
    return listOf(
        // Row 1: Jadwal & Laporan
        AwamButtonItem(
            sectionName = "jadwal",
            title = "JADWAL",
            subtitle = "Shift Kerja",
            icon = AttendanceGlyph.Calendar,
            gradientColors = listOf(Color(0xFF1D4ED8), Color(0xFF3B82F6)),
            enabled = true,
        ),
        AwamButtonItem(
            sectionName = "laporan",
            title = "LAPORAN",
            subtitle = "Rekap Absensi",
            icon = AttendanceGlyph.Chart,
            gradientColors = listOf(Color(0xFF0284C7), Color(0xFF0EA5E9)),
            enabled = true,
        ),
        // Row 2: Masuk & Pulang (Primary actions +50% height)
        AwamButtonItem(
            sectionName = "masuk",
            title = "MASUK",
            subtitle = if (isWorking) "Sudah Masuk (Lock)" else "Sentuh Foto Selfie",
            icon = AttendanceGlyph.Enter,
            gradientColors = if (!isWorking) {
                listOf(Color(0xFF059669), Color(0xFF10B981))
            } else {
                listOf(Color(0xFF475569), Color(0xFF64748B))
            },
            enabled = !isWorking,
            isPrimary = true,
        ),
        AwamButtonItem(
            sectionName = "pulang",
            title = "PULANG",
            subtitle = if (!isWorking) "Terkunci (Belum Masuk)" else "Sentuh Foto Selfie",
            icon = AttendanceGlyph.Exit,
            gradientColors = if (isWorking) {
                listOf(Color(0xFFDC2626), Color(0xFFEF4444))
            } else {
                listOf(Color(0xFF475569), Color(0xFF64748B))
            },
            enabled = isWorking,
            isPrimary = true,
        ),
        // Row 3: Izin & Cuti, Koreksi
        AwamButtonItem(
            sectionName = "form izin",
            title = "IZIN & CUTI",
            subtitle = "Form Pengajuan",
            icon = AttendanceGlyph.Document,
            gradientColors = listOf(Color(0xFFD97706), Color(0xFFF59E0B)),
            enabled = true,
        ),
        AwamButtonItem(
            sectionName = "koreksi",
            title = "KOREKSI",
            subtitle = "Jam Kehadiran",
            icon = AttendanceGlyph.Clock,
            gradientColors = listOf(Color(0xFFEA580C), Color(0xFFFB923C)),
            enabled = true,
        ),
        // Row 4: Slip Gaji, Notifikasi
        AwamButtonItem(
            sectionName = "gaji",
            title = "SLIP GAJI",
            subtitle = "Rincian Gaji",
            icon = AttendanceGlyph.Records,
            gradientColors = listOf(Color(0xFF0F766E), Color(0xFF14B8A6)),
            enabled = true,
        ),
        AwamButtonItem(
            sectionName = "notifikasi",
            title = "NOTIFIKASI",
            subtitle = "Pemberitahuan",
            icon = AttendanceGlyph.Bell,
            gradientColors = listOf(Color(0xFF7C3AED), Color(0xFF8B5CF6)),
            enabled = true,
        ),
        // Row 5: Data Record, Tukar Tugas
        AwamButtonItem(
            sectionName = "data record",
            title = "DATA RECORD",
            subtitle = "Biodata & Arsip",
            icon = AttendanceGlyph.Records,
            gradientColors = listOf(Color(0xFF4338CA), Color(0xFF6366F1)),
            enabled = true,
        ),
        AwamButtonItem(
            sectionName = "tukar jaga",
            title = "TUKAR TUGAS",
            subtitle = "Tukar Shift / Tugas",
            icon = AttendanceGlyph.Shield,
            gradientColors = listOf(Color(0xFF6D28D9), Color(0xFF9333EA)),
            enabled = true,
        ),
        // Button 11: Mode Standard (mengambil lebar jatah 2 kolom / fit window horizontal)
        AwamButtonItem(
            sectionName = "mode standard",
            title = "Exit to mode Standard",
            subtitle = "& Log out",
            icon = AttendanceGlyph.Exit,
            gradientColors = listOf(Color(0xFF334155), Color(0xFF475569)),
            enabled = true,
            isExit = true,
        )
    )
}

internal fun buildAwamGridItems(availableSections: List<String>): List<AwamButtonItem> {
    return buildAwamDashboardItems(isWorking = false, isShiftClosed = false)
}

internal fun getAwamConfig(name: String): AwamButtonItem = when (name.lowercase().trim()) {
    "jadwal", "schedule" -> AwamButtonItem("jadwal", "JADWAL", "Shift Kerja", AttendanceGlyph.Calendar, listOf(Color(0xFF1D4ED8), Color(0xFF3B82F6)))
    "laporan", "report" -> AwamButtonItem("laporan", "LAPORAN", "Rekap Absensi", AttendanceGlyph.Chart, listOf(Color(0xFF0284C7), Color(0xFF0EA5E9)))
    "masuk" -> AwamButtonItem("masuk", "MASUK", "Sentuh Foto Selfie", AttendanceGlyph.Enter, listOf(Color(0xFF059669), Color(0xFF10B981)), isPrimary = true)
    "pulang" -> AwamButtonItem("pulang", "PULANG", "Sentuh Foto Selfie", AttendanceGlyph.Exit, listOf(Color(0xFFDC2626), Color(0xFFEF4444)), isPrimary = true)
    "izin", "form izin", "form_izin" -> AwamButtonItem("form izin", "IZIN & CUTI", "Form Pengajuan", AttendanceGlyph.Document, listOf(Color(0xFFD97706), Color(0xFFF59E0B)))
    "lembur", "overtime" -> AwamButtonItem("lembur", "LEMBUR", "Overtime & Duty", AttendanceGlyph.Clock, listOf(Color(0xFFB45309), Color(0xFFF59E0B)))
    "guard tour", "guard_tour" -> AwamButtonItem("guard tour", "GUARD TOUR", "Ronde Checkpoint", AttendanceGlyph.Shield, listOf(Color(0xFF0F766E), Color(0xFF14B8A6)))
    "patroli ops", "patrol ops", "patrol_ops", "patroli" -> AwamButtonItem("patroli ops", "PATROLI OPS", "Insiden & Handover", AttendanceGlyph.Shield, listOf(Color(0xFF1D4ED8), Color(0xFF3B82F6)))
    "komunikasi", "chat", "incident" -> AwamButtonItem("komunikasi", "KOMUNIKASI", "Chat & Incident", AttendanceGlyph.Bell, listOf(Color(0xFF0284C7), Color(0xFF0EA5E9)))
    "koreksi", "form koreksi", "form_koreksi" -> AwamButtonItem("koreksi", "KOREKSI", "Jam Kehadiran", AttendanceGlyph.Clock, listOf(Color(0xFFEA580C), Color(0xFFFB923C)))
    "gaji", "finance" -> AwamButtonItem("gaji", "SLIP GAJI", "Rincian Gaji", AttendanceGlyph.Records, listOf(Color(0xFF0F766E), Color(0xFF14B8A6)))
    "notifikasi", "info update", "info_update", "pemberitahuan" -> AwamButtonItem("notifikasi", "NOTIFIKASI", "Pemberitahuan", AttendanceGlyph.Bell, listOf(Color(0xFF7C3AED), Color(0xFF8B5CF6)))
    "id_card", "idcard", "id card", "kartu id" -> AwamButtonItem("id_card", "ID CARD", "Kartu Identitas Digital", AttendanceGlyph.Records, listOf(Color(0xFF2563EB), Color(0xFF1D4ED8)))
    "data record", "document", "profile" -> AwamButtonItem("data record", "DATA RECORD", "Biodata & Arsip", AttendanceGlyph.Records, listOf(Color(0xFF4338CA), Color(0xFF6366F1)))
    "tukar jaga", "tukar_jaga", "tukar tugas", "tukar_tugas", "shift swap", "swap" -> AwamButtonItem("tukar jaga", "TUKAR TUGAS", "Tukar Shift / Tugas", AttendanceGlyph.Shield, listOf(Color(0xFF6D28D9), Color(0xFF9333EA)))
    "persetujuan tim", "persetujuan_tim", "team approval", "team_approval" -> AwamButtonItem("persetujuan tim", "PERSETUJUAN TIM", "Approval Regu / Tim", AttendanceGlyph.Shield, listOf(Color(0xFF1E40AF), Color(0xFF3B82F6)))
    "logistik", "catatan logistik", "seragam" -> AwamButtonItem("logistik", "LOGISTIK", "Catatan Seragam & Logistik", AttendanceGlyph.Document, listOf(Color(0xFF0284C7), Color(0xFF38BDF8)))
    "tutup", "mode standard", "mode standar", "standard mode" -> AwamButtonItem("mode standard", "Exit to mode Standard", "& Log out", AttendanceGlyph.Exit, listOf(Color(0xFF334155), Color(0xFF475569)), isExit = true)
    else -> AwamButtonItem(name, name.uppercase(), "Layanan HRIS", AttendanceGlyph.Apps, listOf(Color(0xFF334155), Color(0xFF475569)))
}

@Composable
internal fun AwamDashboardHeader(
    displayName: String,
    jobTitle: String = "",
    today: AttendanceTodayContext?,
    isWorking: Boolean,
    profilePhotoContent: @Composable () -> Unit = {},
    height: Dp = AWAM_HEADER_HEIGHT,
    tenantName: String = "PT. Group Mitra Indonesia",
    modifier: Modifier = Modifier
) {
    val projectName = today?.site?.name?.ifBlank { null } ?: "Kantor Pusat / Proyek"
    val shiftTitle = today?.shift?.name?.ifBlank { null } ?: "Shift Reguler"
    val shiftHours = today?.shift?.let {
        if (!it.startTime.isNullOrBlank() && !it.endTime.isNullOrBlank()) {
            "${it.startTime} - ${it.endTime}"
        } else null
    } ?: "09:00 - 17:30"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = RoundedCornerShape(22.dp),
        color = AttendanceColors.Navy,
        shadowElevation = 8.dp,
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.2f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(0xFF0F172A),
                            Color(0xFF1E293B),
                            Color(0xFF0F766E)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top row: Tenant (Gold) + Project (White) on left; Shift Name + Shift Hours on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tenantName,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFFBBF24),
                            letterSpacing = 0.4.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = projectName,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(80.dp))

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = shiftTitle,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End
                        )
                        Text(
                            text = shiftHours,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF93C5FD),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.End
                        )
                    }
                }

                // Bottom row: Nama Karyawan on left and Badge ON DUTY / OFF DUTY on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = (jobTitle.takeIf { it.isNotBlank() && it != "-" } ?: "Karyawan").uppercase(),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFCD34D),
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = displayName.ifBlank { "Karyawan" },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.width(80.dp))

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isWorking) Color(0xFF10B981) else Color(0xFF475569),
                        border = BorderStroke(
                            1.dp,
                            if (isWorking) Color(0xFF34D399) else Color(0xFF64748B)
                        ),
                        shadowElevation = if (isWorking) 4.dp else 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.5.dp)
                                    .clip(CircleShape)
                                    .background(if (isWorking) Color.White else Color(0xFF94A3B8))
                            )
                            Text(
                                text = if (isWorking) "ON DUTY" else "OFF DUTY",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                letterSpacing = 0.4.sp
                            )
                        }
                    }
                }
            }

            // Profile Photo centered horizontally and vertically, circular, 2x size (72dp)
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp),
                shape = CircleShape,
                color = Color(0xFF1E293B),
                shadowElevation = 8.dp,
                border = BorderStroke(
                    2.5.dp,
                    if (isWorking) Color(0xFF34D399) else Color.White.copy(alpha = 0.45f)
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(modifier = Modifier.graphicsLayer {
                        scaleX = 72f / 76f
                        scaleY = 72f / 76f
                    }) {
                        profilePhotoContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun PrimaryButtonAnimatedSilhouette(
    modifier: Modifier = Modifier,
    isCheckout: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "primaryBtnAnim")
    val starAlpha by infiniteTransition.animateFloat(
        initialValue = 0.20f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "starBlink"
    )
    val driftX by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "polyDriftX"
    )
    val driftY by infiniteTransition.animateFloat(
        initialValue = 6f,
        targetValue = -8f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "polyDriftY"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "polyRotate"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // 1. Bintang blinking dengan warna selain putih
        fun drawColoredBlinkingStar(cx: Float, cy: Float, radius: Float, alpha: Float, starColor: Color) {
            val starPath = Path().apply {
                moveTo(cx, cy - radius)
                lineTo(cx + radius * 0.35f, cy)
                lineTo(cx, cy + radius)
                lineTo(cx - radius * 0.35f, cy)
                close()
                moveTo(cx - radius, cy)
                lineTo(cx, cy + radius * 0.35f)
                lineTo(cx + radius, cy)
                lineTo(cx, cy - radius * 0.35f)
                close()
            }
            drawPath(starPath, starColor.copy(alpha = alpha.coerceIn(0f, 1f)))
            drawCircle(starColor.copy(alpha = alpha.coerceIn(0f, 1f)), radius * 0.35f, Offset(cx, cy))
        }

        val primaryStarColor = if (isCheckout) Color(0xFFFBBF24) else Color(0xFFFFD452)
        val secondaryStarColor = if (isCheckout) Color(0xFFFECDD3) else Color(0xFF6EE7B7)
        val tertiaryStarColor = if (isCheckout) Color(0xFFFFE082) else Color(0xFF38BDF8)

        drawColoredBlinkingStar(w * 0.82f, h * 0.28f, 7.dp.toPx(), starAlpha, primaryStarColor)
        drawColoredBlinkingStar(w * 0.45f, h * 0.72f, 4.8.dp.toPx(), (1f - starAlpha) * 0.75f + 0.15f, secondaryStarColor)
        drawColoredBlinkingStar(w * 0.18f, h * 0.32f, 3.8.dp.toPx(), starAlpha * 0.8f, tertiaryStarColor)

        // 2. Poligonal utama (Wireframe Hexagon)
        val polyCenter = Offset(w * 0.70f + driftX.dp.toPx(), h * 0.50f + driftY.dp.toPx())
        val polyRadius = 20.dp.toPx()
        val polyPath = Path()
        for (i in 0..5) {
            val angle = Math.toRadians((60.0 * i + rotation)).toFloat()
            val px = polyCenter.x + polyRadius * kotlin.math.cos(angle)
            val py = polyCenter.y + polyRadius * kotlin.math.sin(angle)
            if (i == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
        }
        polyPath.close()
        drawPath(
            path = polyPath,
            color = if (isCheckout) Color(0xFFFFD452).copy(alpha = 0.20f) else Color(0xFF71C6CA).copy(alpha = 0.20f),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )

        // 3. Dua animasi poligon dengan ukuran yang lebih kecil
        // Poligon kecil 1: Diamond kecil berputar
        val smallPoly1Center = Offset(w * 0.26f - driftX.dp.toPx() * 0.7f, h * 0.56f - driftY.dp.toPx() * 0.6f)
        val smallPoly1Radius = 10.dp.toPx()
        val smallPoly1Path = Path()
        for (i in 0..3) {
            val angle = Math.toRadians((90.0 * i - rotation * 1.6)).toFloat()
            val px = smallPoly1Center.x + smallPoly1Radius * kotlin.math.cos(angle)
            val py = smallPoly1Center.y + smallPoly1Radius * kotlin.math.sin(angle)
            if (i == 0) smallPoly1Path.moveTo(px, py) else smallPoly1Path.lineTo(px, py)
        }
        smallPoly1Path.close()
        drawPath(
            path = smallPoly1Path,
            color = if (isCheckout) Color(0xFFFBBF24).copy(alpha = 0.18f) else Color(0xFF38BDF8).copy(alpha = 0.18f),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        )

        // Poligon kecil 2: Triangle kecil berputar
        val smallPoly2Center = Offset(w * 0.52f + driftX.dp.toPx() * 0.4f, h * 0.32f + driftY.dp.toPx() * 0.5f)
        val smallPoly2Radius = 6.5.dp.toPx()
        val smallPoly2Path = Path()
        for (i in 0..2) {
            val angle = Math.toRadians((120.0 * i + rotation * 2.2)).toFloat()
            val px = smallPoly2Center.x + smallPoly2Radius * kotlin.math.cos(angle)
            val py = smallPoly2Center.y + smallPoly2Radius * kotlin.math.sin(angle)
            if (i == 0) smallPoly2Path.moveTo(px, py) else smallPoly2Path.lineTo(px, py)
        }
        smallPoly2Path.close()
        drawPath(
            path = smallPoly2Path,
            color = if (isCheckout) Color(0xFFFECDD3).copy(alpha = 0.16f) else Color(0xFFFFD452).copy(alpha = 0.16f),
            style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun AwamButton(
    item: AwamButtonItem,
    modifier: Modifier = Modifier,
    height: Dp = AWAM_BUTTON_HEIGHT,
    onClick: () -> Unit
) {
    val isEnabled = item.enabled
    val isPrimary = item.isPrimary
    Surface(
        onClick = onClick,
        enabled = isEnabled,
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        shadowElevation = if (isEnabled) (if (isPrimary) 7.dp else 4.dp) else 1.dp,
        border = BorderStroke(
            if (isPrimary) 1.8.dp else 1.2.dp,
            if (isEnabled) (if (isPrimary) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.35f))
            else Color.White.copy(alpha = 0.12f)
        ),
        modifier = modifier.height(height)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        if (isEnabled) item.gradientColors
                        else listOf(Color(0xFF334155), Color(0xFF475569))
                    )
                )
                .padding(horizontal = 12.dp, vertical = if (isPrimary) 10.dp else 8.dp)
        ) {
                        if (isPrimary && isEnabled) {
                PrimaryButtonAnimatedSilhouette(
                    modifier = Modifier.matchParentSize(),
                    isCheckout = item.sectionName.lowercase().trim() == "pulang"
                )
            }
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Circular translucent badge for icon (larger for primary buttons)
                val badgeSize = if (isPrimary) 48.dp else 40.dp
                val iconSize = if (isPrimary) 26.dp else 22.dp
                Box(
                    modifier = Modifier
                        .size(badgeSize)
                        .clip(CircleShape)
                        .background(
                            if (isEnabled) (if (isPrimary) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.22f))
                            else Color.White.copy(alpha = 0.10f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AttendanceIcon(
                        item.icon,
                        Modifier.size(iconSize),
                        if (isEnabled) Color.White else Color(0xFF94A3B8)
                    )
                }

                // Text labels
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = item.title,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isPrimary) 15.5.sp else 13.5.sp,
                        color = if (isEnabled) Color.White else Color(0xFFCBD5E1),
                        lineHeight = if (isPrimary) 19.sp else 16.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.subtitle,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = if (isPrimary) 11.sp else 10.sp,
                        color = if (isEnabled) Color.White.copy(alpha = 0.9f) else Color(0xFF94A3B8),
                        lineHeight = if (isPrimary) 14.sp else 13.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun AwamExitButton(
    item: AwamButtonItem,
    modifier: Modifier = Modifier,
    height: Dp = AWAM_BUTTON_HEIGHT,
    onDoubleTap: () -> Unit,
    onHold4s: () -> Unit,
) {
    var lastTapTime by remember { mutableLongStateOf(0L) }
    val coroutineScope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        shadowElevation = 4.dp,
        border = BorderStroke(1.2.dp, Color.White.copy(alpha = if (isPressed) 0.65f else 0.35f)),
        modifier = modifier
            .height(height)
            .pointerInput(onDoubleTap, onHold4s) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    var holdCompleted = false
                    val holdJob = coroutineScope.launch {
                        delay(4000L)
                        holdCompleted = true
                        onHold4s()
                    }
                    val up = waitForUpOrCancellation()
                    holdJob.cancel()
                    isPressed = false
                    if (up != null && !holdCompleted) {
                        val now = System.currentTimeMillis()
                        if (now - lastTapTime < 450L) {
                            lastTapTime = 0L
                            onDoubleTap()
                        } else {
                            lastTapTime = now
                        }
                    } else if (up == null) {
                        lastTapTime = 0L
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        if (isPressed) listOf(Color(0xFF1E293B), Color(0xFF334155))
                        else item.gradientColors
                    )
                )
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    AttendanceIcon(
                        item.icon,
                        Modifier.size(22.dp),
                        Color.White
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Exit to mode Standard",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.5.sp,
                        color = Color.White,
                        lineHeight = 17.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "& Log out",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = Color.White.copy(alpha = 0.92f),
                        lineHeight = 15.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
internal fun AwamDashboardPage(
    displayName: String,
    jobTitle: String = "",
    today: AttendanceTodayContext?,
    isWorking: Boolean,
    loading: Boolean = false,
    error: String? = null,
    emergencyDutyChecked: Boolean = false,
    onToggleEmergencyDuty: (Boolean) -> Unit = {},
    profilePhotoContent: @Composable () -> Unit = {},
    onDirectCheckin: () -> Unit,
    onDirectCheckout: () -> Unit,
    onOpenSection: (String) -> Unit,
    onToggleAwamMode: () -> Unit,
    onLogout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val items = remember(isWorking) {
        buildAwamDashboardItems(isWorking = isWorking)
    }
    val gridItems = remember(items) { items.take(10) }
    val exitItem = remember(items) { items.getOrNull(10) }
    val rows = remember(gridItems) { gridItems.chunked(2) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .background(Color(0xFF0F172A))
    ) {
        val usableHeight = maxHeight
        val dynamicHeaderHeight = (usableHeight * 0.172f).coerceIn(136.dp, 155.dp)
        val dynamicSpacing = (usableHeight * 0.012f).coerceIn(8.dp, 13.dp)
        val verticalPadding = 10.dp
        val totalGaps = dynamicSpacing * 6
        val reserved = dynamicHeaderHeight + totalGaps + (verticalPadding * 2)
        val availableForButtons = (usableHeight - reserved).coerceAtLeast(320.dp)

        // 6.5 units total: 5 standard rows (1.0 each) + 1 primary row (1.5)
        val dynamicBaseBtnHeight = (availableForButtons / 6.5f).coerceAtLeast(56.dp)
        val dynamicPrimaryBtnHeight = dynamicBaseBtnHeight * 1.5f // +50% height for Masuk & Pulang

        AttendanceWaves(Modifier.matchParentSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = verticalPadding),
            verticalArrangement = Arrangement.spacedBy(dynamicSpacing)
        ) {
            AwamDashboardHeader(
                displayName = displayName,
                jobTitle = jobTitle,
                today = today,
                isWorking = isWorking,
                profilePhotoContent = profilePhotoContent,
                height = dynamicHeaderHeight,
            )

            if (!error.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error,
                        color = Color(0xFF991B1B),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            if (today?.overtimePolicy?.emergencyCheckinAvailable == true && today.dutyStatus == DutyStatus.OFF_DUTY) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (emergencyDutyChecked) Color(0xFFFFFBEB) else Color(0xFF1E293B),
                    border = BorderStroke(1.dp, if (emergencyDutyChecked) Color(0xFFF59E0B) else Color(0xFF334155)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Switch(
                            checked = emergencyDutyChecked,
                            onCheckedChange = onToggleEmergencyDuty,
                            enabled = !loading
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Check-in Penebalan / Darurat",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = if (emergencyDutyChecked) Color(0xFF0F172A) else Color.White,
                            )
                            Text(
                                "Hari Off / tanpa roster. Aktifkan bila bertugas atas perintah darurat PIC Client.",
                                fontSize = 11.sp,
                                color = if (emergencyDutyChecked) Color(0xFF475569) else Color(0xFFCBD5E1),
                            )
                        }
                    }
                }
            }

            // 10 Tombol dalam 5 baris x 2 kolom
            rows.forEachIndexed { rowIndex, rowItems ->
                val isRowPrimary = rowIndex == 1 // Row 2: Masuk & Pulang (+50% height)
                val rowHeight = if (isRowPrimary) dynamicPrimaryBtnHeight else dynamicBaseBtnHeight

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { item ->
                        AwamButton(
                            item = item,
                            height = rowHeight,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                when (item.sectionName.lowercase().trim()) {
                                    "masuk" -> onDirectCheckin()
                                    "pulang" -> onDirectCheckout()
                                    "mode standard", "mode standar", "standard mode", "tutup" -> onToggleAwamMode()
                                    else -> onOpenSection(item.sectionName)
                                }
                            }
                        )
                    }
                }
            }

            // Button 11: Mode Standard & Logout - 2 arah
            exitItem?.let { item ->
                AwamExitButton(
                    item = item,
                    height = dynamicBaseBtnHeight,
                    modifier = Modifier.fillMaxWidth(),
                    onDoubleTap = onToggleAwamMode,
                    onHold4s = onLogout
                )
            }
        }
    }
}

@Composable
private fun IosNavigationModal(
    availableSections: List<String>,
    isAwamMode: Boolean = false,
    onToggleAwamMode: () -> Unit = {},
    onDismiss: () -> Unit,
    onSelectSection: (String) -> Unit
) {
    var lastHeaderClickTime by remember { mutableLongStateOf(0L) }
    val handleHeaderClick = {
        val now = System.currentTimeMillis()
        if (now - lastHeaderClickTime < 500L) {
            onToggleAwamMode()
            onDismiss()
        }
        lastHeaderClickTime = now
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 20.dp).fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        containerColor = if (isAwamMode) Color(0xFFF1F5F9) else Color(0xFFF8FAFC),
        tonalElevation = 6.dp,
        title = null,
        confirmButton = {},
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Bar with Grabber Pill & Mode Switcher
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = handleHeaderClick),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Grabber Pill
                    Box(
                        modifier = Modifier
                            .size(38.dp, 5.dp)
                            .clip(CircleShape)
                            .background(if (isAwamMode) Color(0xFF94A3B8) else Color(0xFFCBD5E1))
                    )

                    Spacer(Modifier.height(2.dp))

                    Text(
                        if (isAwamMode) "Mode Simple" else "Layanan Kepegawaian",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A),
                        fontSize = 17.sp
                    )
                    Text(
                        if (isAwamMode) "Mode Cepat & Sederhana • Klik Cepat 2x untuk Ganti Mode"
                        else "Pilih modul atau layanan mandiri HRIS",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B),
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center
                    )

                    // Interactive Pill Switch
                    Surface(
                        onClick = {
                            onToggleAwamMode()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isAwamMode) Color(0xFFFEF3C7) else Color(0xFFE2E8F0),
                        border = BorderStroke(1.dp, if (isAwamMode) Color(0xFFF59E0B) else Color(0xFFCBD5E1)),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                Modifier.size(7.dp).clip(CircleShape)
                                    .background(if (isAwamMode) Color(0xFFD97706) else Color(0xFF475569))
                            )
                            Text(
                                if (isAwamMode) "Mode Simple Aktif (Tombol Besar) • Sentuh untuk Mode Standard"
                                else "Mode Standard • Sentuh / Klik Cepat 2x untuk Mode Simple",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAwamMode) Color(0xFF92400E) else Color(0xFF334155)
                            )
                        }
                    }
                }

                if (isAwamMode) {
                    // Mode Simple: Tombol Besar dan Sederhana Warna-Warni Grid 2 Kolom x 5 Baris
                    val gridItems = remember(availableSections) { buildAwamGridItems(availableSections) }
                    val rows = remember(gridItems) { gridItems.chunked(2) }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                rowItems.forEach { item ->
                                    AwamButton(
                                        item = item,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            if (item.isExit) {
                                                onDismiss()
                                            } else {
                                                onDismiss()
                                                onSelectSection(item.sectionName)
                                            }
                                        }
                                    )
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }

                        if (gridItems.none { it.isExit }) {
                            Spacer(Modifier.height(4.dp))
                            Button(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF334155),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier.fillMaxWidth().height(44.dp)
                            ) {
                                Text("Tutup", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    // Grouped Card (Mode Standar iOS List)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White,
                        border = BorderStroke(0.5.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            if (availableSections.isEmpty()) {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Text("Layanan belum tersedia untuk akun ini.", color = Color(0xFF64748B), fontSize = 13.sp)
                                }
                            } else {
                                availableSections.forEachIndexed { index, sectionName ->
                                    val config = when (sectionName.lowercase()) {
                                        "presensi" -> IosMenuConfig(AttendanceGlyph.Enter, Color(0xFFE6F4EA), Color(0xFF137333), "Pencatatan jam masuk dan pulang kerja")
                                        "izin" -> IosMenuConfig(AttendanceGlyph.Document, Color(0xFFFEF7E0), Color(0xFFB06000), "Permohonan cuti, sakit, dan izin kerja")
                                        "jadwal" -> IosMenuConfig(AttendanceGlyph.Calendar, Color(0xFFE8F0FE), Color(0xFF1A73E8), "Kalender kerja & jadwal giliran shift")
                                        "antrean" -> IosMenuConfig(AttendanceGlyph.Shield, Color(0xFFFCE8E6), Color(0xFFC5221F), "Sinkronisasi bukti presensi tertunda")
                                        "koreksi" -> IosMenuConfig(AttendanceGlyph.Clock, Color(0xFFFFF3E0), Color(0xFFE65100), "Koreksi jam dan lupa presensi masuk/pulang")
                                        "gaji" -> IosMenuConfig(AttendanceGlyph.Records, Color(0xFFE8F5E9), Color(0xFF2E7D32), "Slip gaji bulanan & rincian take home pay")
                                        "persetujuan tim" -> IosMenuConfig(AttendanceGlyph.Shield, Color(0xFFE8F0FE), Color(0xFF1A73E8), "Izin tidak hadir dan penggantian anggota regu")
                                        "tukar tugas", "tukar jaga" -> IosMenuConfig(AttendanceGlyph.Shield, Color(0xFFF3E8FD), Color(0xFF7C3AED), "Pertukaran jadwal dinas antar-rekan satu site")
                                        "data record" -> IosMenuConfig(AttendanceGlyph.Records, Color(0xFFEDE7F6), Color(0xFF512DA8), "Arsip biometrik & riwayat audit presensi")
                                        "notifikasi" -> IosMenuConfig(AttendanceGlyph.Bell, Color(0xFFF3E8FD), Color(0xFF7627BB), "Pengumuman dan pemberitahuan penting")
                                        "logistik", "catatan logistik", "seragam" -> IosMenuConfig(AttendanceGlyph.Document, Color(0xFFE0F2FE), Color(0xFF0369A1), "Tanda terima perlengkapan & seragam")
                                        "report", "laporan" -> IosMenuConfig(AttendanceGlyph.Chart, Color(0xFFE0F2FE), Color(0xFF0284C7), "Rekapitulasi dan riwayat absensi")
                                        else -> IosMenuConfig(AttendanceGlyph.Apps, Color(0xFFF1F5F9), Color(0xFF475569), "Layanan dan konfigurasi mandiri")
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onDismiss()
                                                onSelectSection(sectionName)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        // iOS Squircle Icon
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(config.iconBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AttendanceIcon(config.icon, Modifier.size(20.dp), config.iconTint)
                                        }

                                        // Texts
                                        val mock = isMockPage(sectionName)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    sectionName,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 15.sp,
                                                    color = Color(0xFF0F172A)
                                                )
                                                if (mock) {
                                                    Text(
                                                        "**",
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 14.sp,
                                                        color = Color(0xFFEF4444)
                                                    )
                                                }
                                            }
                                            Text(
                                                if (mock) "${config.desc} • [Fitur Mock / Orphan]" else config.desc,
                                                fontSize = 11.sp,
                                                color = if (mock) Color(0xFFDC2626) else Color(0xFF64748B),
                                                lineHeight = 14.sp
                                            )
                                        }

                                        // iOS Chevron
                                        Text(
                                            ">",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = Color(0xFFCBD5E1)
                                        )
                                    }

                                    if (index < availableSections.size - 1) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 64.dp),
                                            thickness = 0.5.dp,
                                            color = Color(0xFFF1F5F9)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // iOS Bottom Close Button
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE2E8F0),
                            contentColor = Color(0xFF1E293B)
                        ),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Text("Tutup", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
        }
    )
}

@Composable
private fun AttendanceAction(title: String, subtitle: String, icon: AttendanceGlyph, colors: List<Color>,
                             enabled: Boolean, modifier: Modifier, action: () -> Unit) {
    Surface(onClick = action, enabled = enabled, modifier = modifier.heightIn(min = 124.dp),
        shape = RoundedCornerShape(19.dp), color = Color.Transparent) {
        Column(Modifier.background(Brush.linearGradient(colors.map { it.copy(alpha = if (enabled) 1f else .53f) }))
            .padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            AttendanceIcon(icon, Modifier.size(26.dp), Color.White)
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            Text(subtitle, color = Color.White, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun AttendanceReport(today: AttendanceTodayContext?, receipt: AttendanceReceipt?, loading: Boolean,
                             onRefresh: () -> Unit, onQueue: () -> Unit) {
    AttendancePanel(warm = true) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("REPORT", color = AttendanceColors.Gold, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 11.sp)
                OutlinedButton(onClick = onRefresh, enabled = !loading, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    AttendanceIcon(AttendanceGlyph.Refresh, Modifier.size(18.dp), AttendanceColors.Navy)
                    Spacer(Modifier.width(6.dp)); Text("Refresh", fontSize = 11.sp)
                }
            }
            Text("Attendance Hari Ini", fontSize = 21.sp, fontWeight = FontWeight.Bold)
            if (today?.checkinTime == null && today?.checkoutTime == null) Text(
                "Belum ada presensi yang terkonfirmasi untuk hari ini.", fontSize = 13.sp, color = AttendanceColors.Muted)
            listOf("Masuk" to today?.checkinTime, "Pulang" to today?.checkoutTime).forEach { (label, time) ->
                if (time != null) Surface(shape = RoundedCornerShape(14.dp), color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE4E7E8))) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        AttendanceIcon(AttendanceGlyph.Document, Modifier.size(26.dp), AttendanceColors.Navy)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(label, fontWeight = FontWeight.Bold)
                            Text(time, fontSize = 13.sp, color = AttendanceColors.Muted)
                        }
                    }
                }
            }
            receipt?.let {
                Notice("${it.message}\nStatus: ${it.status}\nBukti: ${it.receiptId}\nWaktu server: ${it.occurredAt}", false)
            }
            TextButton(onClick = onQueue) { Text("Lihat antrean & bukti pengiriman", fontSize = 12.sp) }
        }
    }
}

@Composable
internal fun Notice(message: String, error: Boolean) {
    Surface(shape = RoundedCornerShape(12.dp), color = if (error) Color(0xFFFFECE8) else Color(0xFFEAF3F5),
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(message, Modifier.padding(12.dp), fontSize = 12.sp, lineHeight = 17.sp,
            color = if (error) Color(0xFF8E3532) else AttendanceColors.Navy)
    }
}

@Composable
private fun AttendanceWaves(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRect(Brush.linearGradient(listOf(Color(0xFFF8F7F3), Color(0xFFEAF2F4), Color(0xFFF8F2E5))))
        for (i in 0..16) {
            val gap = i * 7.dp.toPx()
            val path = Path().apply {
                moveTo(w + gap, -.1f * h)
                cubicTo(-w * .1f + gap, h * .12f, w * 1.1f + gap, h * .48f, -w * .1f + gap, h)
            }
            drawPath(path, Color(0xFF7BB9CE).copy(alpha = .055f), style = Stroke(4.dp.toPx()))
            if (i == 0 || i == 16) drawPath(path, AttendanceColors.Gold.copy(alpha = .2f), style = Stroke(1.dp.toPx()))
        }
    }
}

@Composable
internal fun SubHeaderAnimatedDecor(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "subHeaderAnim")
    val twinkle1 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle1"
    )
    val twinkle2 by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle2"
    )
    val driftX by infiniteTransition.animateFloat(
        initialValue = -12f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(6500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftX"
    )
    val driftY by infiniteTransition.animateFloat(
        initialValue = 8f,
        targetValue = -10f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "driftY"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Subtle background architecture silhouette
        val building = Path().apply {
            moveTo(w * 0.65f, h)
            lineTo(w * 0.72f, h * 0.45f)
            lineTo(w * 0.86f, h * 0.28f)
            lineTo(w * 0.96f, h * 0.55f)
            lineTo(w, h)
            close()
        }
        drawPath(building, Color(0xFF71C6CA).copy(alpha = 0.07f))

                // Star drawer (twinkling 4-point diamond stars with vibrant non-white colors)
        fun drawColoredStar(cx: Float, cy: Float, radius: Float, alpha: Float, starColor: Color) {
            val starPath = Path().apply {
                moveTo(cx, cy - radius)
                lineTo(cx + radius * 0.35f, cy)
                lineTo(cx, cy + radius)
                lineTo(cx - radius * 0.35f, cy)
                close()
                moveTo(cx - radius, cy)
                lineTo(cx, cy + radius * 0.35f)
                lineTo(cx + radius, cy)
                lineTo(cx, cy - radius * 0.35f)
                close()
            }
            drawPath(starPath, starColor.copy(alpha = alpha.coerceIn(0f, 1f)))
            drawCircle(starColor.copy(alpha = alpha.coerceIn(0f, 1f)), radius * 0.32f, Offset(cx, cy))
        }

        drawColoredStar(w * 0.12f, h * 0.25f, 6.dp.toPx(), twinkle1, Color(0xFFFBBF24)) // Vibrant Amber Star
        drawColoredStar(w * 0.42f, h * 0.70f, 4.5.dp.toPx(), twinkle2, Color(0xFF38BDF8)) // Vibrant Sky Cyan Star
        drawColoredStar(w * 0.78f, h * 0.22f, 7.dp.toPx(), twinkle2 * 0.9f, Color(0xFFFFD452)) // Warm Golden Star
        drawColoredStar(w * 0.92f, h * 0.68f, 5.dp.toPx(), twinkle1 * 0.85f, Color(0xFF34D399)) // Vibrant Mint Star
        drawColoredStar(w * 0.58f, h * 0.30f, 4.dp.toPx(), (twinkle1 + twinkle2) * 0.45f, Color(0xFFA78BFA)) // Soft Violet Star

        // Floating polygon 1 (Wireframe Hexagon) drifting & rotating slowly
        val hexCenter = Offset(w * 0.75f + driftX.dp.toPx(), h * 0.55f + driftY.dp.toPx())
        val hexRadius = 26.dp.toPx()
        val hexPath = Path()
        for (i in 0..5) {
            val angle = Math.toRadians((60.0 * i + rotation)).toFloat()
            val px = hexCenter.x + hexRadius * kotlin.math.cos(angle)
            val py = hexCenter.y + hexRadius * kotlin.math.sin(angle)
            if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
        }
        hexPath.close()
        drawPath(
            path = hexPath,
            color = Color(0xFF71C6CA).copy(alpha = 0.12f),
            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
        )

        // Floating polygon 2 (Diamond polygon drifting on left)
        val polyCenter = Offset(w * 0.24f - driftX.dp.toPx() * 0.7f, h * 0.60f - driftY.dp.toPx() * 0.6f)
        val polyRadius = 16.dp.toPx()
        val polyPath = Path()
        for (i in 0..3) {
            val angle = Math.toRadians((90.0 * i - rotation * 1.5)).toFloat()
            val px = polyCenter.x + polyRadius * kotlin.math.cos(angle)
            val py = polyCenter.y + polyRadius * kotlin.math.sin(angle)
            if (i == 0) polyPath.moveTo(px, py) else polyPath.lineTo(px, py)
        }
        polyPath.close()
        drawPath(
            path = polyPath,
            color = Color(0xFFFFD452).copy(alpha = 0.10f),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        )

        // Floating polygon 3 (Ukuran lebih kecil: Diamond kecil drifting & berputar)
        val smallPoly1Center = Offset(w * 0.50f + driftX.dp.toPx() * 0.6f, h * 0.35f - driftY.dp.toPx() * 0.5f)
        val smallPoly1Radius = 9.dp.toPx()
        val smallPoly1Path = Path()
        for (i in 0..3) {
            val angle = Math.toRadians((90.0 * i - rotation * 2.0)).toFloat()
            val px = smallPoly1Center.x + smallPoly1Radius * kotlin.math.cos(angle)
            val py = smallPoly1Center.y + smallPoly1Radius * kotlin.math.sin(angle)
            if (i == 0) smallPoly1Path.moveTo(px, py) else smallPoly1Path.lineTo(px, py)
        }
        smallPoly1Path.close()
        drawPath(
            path = smallPoly1Path,
            color = Color(0xFF38BDF8).copy(alpha = 0.16f),
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        )

        // Floating polygon 4 (Ukuran lebih kecil: Triangle kecil drifting & berputar)
        val smallPoly2Center = Offset(w * 0.85f - driftX.dp.toPx() * 0.5f, h * 0.70f + driftY.dp.toPx() * 0.4f)
        val smallPoly2Radius = 6.5.dp.toPx()
        val smallPoly2Path = Path()
        for (i in 0..2) {
            val angle = Math.toRadians((120.0 * i + rotation * 2.5)).toFloat()
            val px = smallPoly2Center.x + smallPoly2Radius * kotlin.math.cos(angle)
            val py = smallPoly2Center.y + smallPoly2Radius * kotlin.math.sin(angle)
            if (i == 0) smallPoly2Path.moveTo(px, py) else smallPoly2Path.lineTo(px, py)
        }
        smallPoly2Path.close()
        drawPath(
            path = smallPoly2Path,
            color = Color(0xFFFBBF24).copy(alpha = 0.15f),
            style = Stroke(width = 0.9.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
internal fun CoreTabSubHeaderBar(
    tag: String,
    title: String,
    badgeText: String,
    badgeColor: Color = Color(0xFFFFE3A5),
    badgeBgColor: Color = Color.White.copy(alpha = 0.15f),
    infoIcon: AttendanceGlyph = AttendanceGlyph.Clock,
    infoText: String,
    siteName: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AttendanceColors.Navy,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color(0xFF71C6CA).copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            AttendanceColors.Navy,
                            Color(0xFF124E68),
                            AttendanceColors.Teal
                        )
                    )
                )
        ) {
            SubHeaderAnimatedDecor(Modifier.matchParentSize())
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Row 1: Tag & Status Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tag.uppercase(),
                        color = Color(0xFFE7C575),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        fontSize = 9.5.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeBgColor
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                        )
                    }
                }

                // Row 2: Title (Big font)
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(Modifier.height(2.dp))

                // Row 3: Info Text with Icon + Penugasan Unit / Site
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        AttendanceIcon(infoIcon, Modifier.size(13.dp), Color(0xFF9EEBCC))
                        Text(
                            text = infoText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFCFDFE9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(start = 8.dp)
                    ) {
                        Text(
                            text = "Unit:",
                            fontSize = 10.5.sp,
                            color = Color(0xFFCFDFE9).copy(alpha = 0.8f)
                        )
                        Text(
                            text = siteName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun HeroArchitecture(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val building = Path().apply {
            moveTo(w * .59f, h); lineTo(w * .66f, h * .4f); lineTo(w * .83f, h * .24f)
            lineTo(w * .95f, h * .53f); lineTo(w, h); close()
        }
        drawPath(building, Color(0xFF71C6CA).copy(alpha = .09f))
        for (i in 0..8) {
            val x = w * (.63f + i * .043f)
            drawLine(Color.White.copy(alpha = .09f), Offset(x, h), Offset(x + w * .045f, h * .3f), .6.dp.toPx())
            val y = h * (.43f + i * .07f)
            drawLine(Color.White.copy(alpha = .07f), Offset(w * .64f, y), Offset(w, y - h * .11f), .6.dp.toPx())
        }
    }
}

internal enum class AttendanceGlyph { Bell, Language, Person, Apps, Enter, Exit, Camera, Document, Chart, Records, Calendar, Shield, Pin, Gps, Wifi, Clock, Refresh, Qr }

/** Shared outline icons, kept native and dependency-free. */
@Composable
internal fun AttendanceIcon(icon: AttendanceGlyph, modifier: Modifier, tint: Color) {
    Canvas(modifier) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(1.7f, cap = StrokeCap.Round)
            fun line(x: Float, y: Float, a: Float, b: Float) = drawLine(tint, Offset(x, y), Offset(a, b), 1.7f, StrokeCap.Round)
            fun poly(vararg pts: Pair<Float, Float>) {
                val path = Path().apply { moveTo(pts[0].first, pts[0].second); pts.drop(1).forEach { lineTo(it.first, it.second) } }
                drawPath(path, tint, style = stroke)
            }
            when (icon) {
                AttendanceGlyph.Enter, AttendanceGlyph.Exit -> {
                    if (icon == AttendanceGlyph.Enter) drawCircle(tint, 9f, Offset(12f, 12f), style = stroke)
                    else poly(10f to 3f, 4f to 3f, 4f to 21f, 10f to 21f)
                    line(6f, 12f, 19f, 12f); poly(14f to 7f, 19f to 12f, 14f to 17f)
                }
                AttendanceGlyph.Camera -> { poly(3f to 7f, 7f to 7f, 9f to 4f, 15f to 4f, 17f to 7f, 21f to 7f, 21f to 20f, 3f to 20f, 3f to 7f); drawCircle(tint, 4f, Offset(12f, 13f), style = stroke) }
                AttendanceGlyph.Document -> { poly(5f to 2f, 14f to 2f, 20f to 8f, 20f to 22f, 5f to 22f, 5f to 2f); poly(14f to 2f, 14f to 8f, 20f to 8f); line(9f, 14f, 16f, 14f); line(9f, 18f, 14f, 18f) }
                AttendanceGlyph.Chart -> { line(3f, 22f, 21f, 22f); line(6f, 17f, 6f, 9f); line(12f, 17f, 12f, 3f); line(18f, 17f, 18f, 6f) }
                AttendanceGlyph.Records -> { drawOval(tint, Offset(4f, 2f), Size(16f, 7f), style = stroke); line(4f, 5f, 4f, 19f); line(20f, 5f, 20f, 19f); drawArc(tint, 0f, 180f, false, Offset(4f, 9f), Size(16f, 7f), style = stroke); drawArc(tint, 0f, 180f, false, Offset(4f, 15f), Size(16f, 7f), style = stroke) }
                AttendanceGlyph.Calendar -> { drawRect(tint, Offset(3f, 5f), Size(18f, 17f), style = stroke); line(3f, 10f, 21f, 10f); line(7f, 2f, 7f, 7f); line(17f, 2f, 17f, 7f); drawCircle(tint, 2f, Offset(12f, 16f)) }
                AttendanceGlyph.Shield -> { poly(12f to 2f, 21f to 6f, 19f to 16f, 12f to 22f, 5f to 16f, 3f to 6f, 12f to 2f); poly(8f to 11f, 11f to 14f, 16f to 8f) }
                AttendanceGlyph.Pin -> { val path = Path().apply { moveTo(12f, 22f); cubicTo(0f, 9f, 4f, 2f, 12f, 2f); cubicTo(20f, 2f, 24f, 9f, 12f, 22f) }; drawPath(path, tint, style = stroke); drawCircle(tint, 3f, Offset(12f, 9f), style = stroke) }
                AttendanceGlyph.Gps -> { drawCircle(tint, 7f, Offset(12f, 12f), style = stroke); drawCircle(tint, 3f, Offset(12f, 12f)); line(12f, 1f, 12f, 6f); line(12f, 18f, 12f, 23f); line(1f, 12f, 6f, 12f); line(18f, 12f, 23f, 12f) }
                AttendanceGlyph.Wifi -> { for (r in listOf(10f, 7f, 4f)) drawArc(tint, 220f, 100f, false, Offset(12f - r, 15f - r), Size(r * 2, r * 2), style = stroke); drawCircle(tint, 1.6f, Offset(12f, 18f)) }
                AttendanceGlyph.Clock -> { drawCircle(tint, 9f, Offset(12f, 12f), style = stroke); poly(12f to 6f, 12f to 12f, 16f to 15f) }
                AttendanceGlyph.Refresh -> { drawArc(tint, 40f, 285f, false, Offset(3f, 3f), Size(18f, 18f), style = stroke); poly(15f to 3f, 20f to 7f, 21f to 2f) }
                AttendanceGlyph.Apps, AttendanceGlyph.Qr -> { for (x in listOf(3f, 14f)) for (y in listOf(3f, 14f)) drawRect(tint, Offset(x, y), Size(7f, 7f), style = if (icon == AttendanceGlyph.Qr) stroke else androidx.compose.ui.graphics.drawscope.Fill) }
                AttendanceGlyph.Person -> { drawCircle(tint, 4f, Offset(12f, 6f)); val path = Path().apply { moveTo(4f, 22f); cubicTo(1f, 7f, 23f, 7f, 20f, 22f); close() }; drawPath(path, tint) }
                AttendanceGlyph.Bell -> { poly(4f to 17f, 6f to 13f, 6f to 8f, 9f to 4f, 15f to 4f, 18f to 8f, 18f to 13f, 20f to 17f, 4f to 17f); drawArc(tint, 0f, 180f, false, Offset(9f, 17f), Size(6f, 5f), style = stroke); line(12f, 2f, 12f, 4f) }
                AttendanceGlyph.Language -> { line(3f, 5f, 15f, 5f); line(9f, 2f, 9f, 5f); poly(5f to 8f, 9f to 12f, 14f to 15f); poly(13f to 5f, 10f to 11f, 3f to 16f); poly(13f to 22f, 18f to 10f, 23f to 22f); line(15f, 18f, 21f, 18f) }
            }
        }
    }
}

@Preview(name = "Attendance · synthetic design", widthDp = 393, heightDp = 1500)
@Composable
private fun AttendanceReferencePreview() {
    AttendanceDashboard(
        displayName = "Nama Pegawai",
        jobTitle = "Security Officer",
        profilePhotoContent = { AttendanceIcon(AttendanceGlyph.Person, Modifier.size(64.dp), Color.White) },
        today = AttendanceTodayContext("2026-09-16", DutyStatus.OFF_DUTY, null, null,
            AttendanceSite(null, "Head Office", null, null, 100.0), AttendanceShift("N", "09:00", "17:30"),
            AttendancePolicy(true, true, true), true),
        loading = false, error = null, receipt = null, selectedMethod = "gps", hasSelfie = false,
        hasQr = false, canCheckin = false, canCheckout = false, deviceTime = "19:33:03",
        onRefresh = {}, onSelfie = {}, onSelectGps = {}, onScanQr = {}, onCheckin = {}, onCheckout = {},
        onLogout = {}, availableSections = listOf("Presensi", "Antrean", "Jadwal", "Izin", "Notifikasi"),
        onOpenSection = {}, selfieContent = { Text("Belum ada foto") }, designPreview = true,
    )
}
@Composable
internal fun FloatingNavAction(label: String, isLeftNav: Boolean, isSelected: Boolean = false, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .clickable { onClick() }
            .background(if (isSelected) AttendanceColors.Teal else Color.Transparent)
    ) {
        val tint = if (isSelected) Color.White else Color.White.copy(alpha = 0.6f)
        if (label == "Home") {
            AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(24.dp), tint)
        } else {
            androidx.compose.foundation.Canvas(Modifier.size(22.dp)) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    if (isLeftNav) {
                        moveTo(size.width * 0.6f, size.height * 0.2f)
                        lineTo(size.width * 0.3f, size.height * 0.5f)
                        lineTo(size.width * 0.6f, size.height * 0.8f)
                        moveTo(size.width * 0.9f, size.height * 0.2f)
                        lineTo(size.width * 0.6f, size.height * 0.5f)
                        lineTo(size.width * 0.9f, size.height * 0.8f)
                    } else {
                        moveTo(size.width * 0.4f, size.height * 0.2f)
                        lineTo(size.width * 0.7f, size.height * 0.5f)
                        lineTo(size.width * 0.4f, size.height * 0.8f)
                        moveTo(size.width * 0.1f, size.height * 0.2f)
                        lineTo(size.width * 0.4f, size.height * 0.5f)
                        lineTo(size.width * 0.1f, size.height * 0.8f)
                    }
                }
                drawPath(
                    path = path,
                    color = tint,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = 4.5f,
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
internal fun FloatingAttendanceSuccessAlert(
    state: AttendanceSuccessAlertState?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state != null,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        ) + scaleIn(
            initialScale = 0.88f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        ) + fadeIn(animationSpec = tween(250)),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(250, easing = FastOutSlowInEasing)
        ) + scaleOut(targetScale = 0.92f) + fadeOut(animationSpec = tween(200)),
        modifier = modifier.zIndex(100f)
    ) {
        if (state != null) {
            val infiniteTransition = rememberInfiniteTransition(label = "pulseRing")
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 1.38f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1300, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pulseScale"
            )
            val pulseAlpha by infiniteTransition.animateFloat(
                initialValue = 0.5f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1300, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "pulseAlpha"
            )

            val primaryGreen = Color(0xFF10B981)
            val darkGreen = Color(0xFF047857)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDismiss() },
                shape = RoundedCornerShape(22.dp),
                color = Color.White,
                border = BorderStroke(
                    1.5.dp,
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF34D399),
                            Color(0xFF10B981),
                            Color(0xFF059669)
                        )
                    )
                ),
                shadowElevation = 12.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFF0FDF4),
                                    Color(0xFFFFFFFF),
                                    Color(0xFFECFDF5)
                                )
                            )
                        )
                ) {
                    // Siluet transparan di background alert
                    AttendanceIcon(
                        icon = if (state.isCheckin) AttendanceGlyph.Enter else AttendanceGlyph.Exit,
                        modifier = Modifier
                            .size(76.dp)
                            .align(Alignment.CenterEnd)
                            .offset(x = 14.dp, y = 10.dp)
                            .graphicsLayer(alpha = 0.08f),
                        tint = primaryGreen
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Badge Ikon Sukses dengan animasi pulse ripple ring
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .graphicsLayer(
                                        scaleX = pulseScale,
                                        scaleY = pulseScale,
                                        alpha = pulseAlpha
                                    )
                                    .clip(CircleShape)
                                    .background(primaryGreen)
                            )
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF34D399), darkGreen)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                AttendanceIcon(
                                    icon = if (state.isCheckin) AttendanceGlyph.Enter else AttendanceGlyph.Exit,
                                    modifier = Modifier.size(22.dp),
                                    tint = Color.White
                                )
                            }
                        }

                        // Text Column:
                        // Baris 1: "Cek In Berhasil" / "Cek Out Berhasil"
                        // Baris 2: "{tunjukkan waktu dari jam sampai detik}"
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = state.title,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF064E3B),
                                    letterSpacing = 0.2.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(0xFFD1FAE5))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "Sukses ✓",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = darkGreen
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                AttendanceIcon(
                                    icon = AttendanceGlyph.Clock,
                                    modifier = Modifier.size(13.dp),
                                    tint = Color(0xFF059669)
                                )
                                Text(
                                    text = state.timeText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF047857)
                                )
                            }
                        }

                        // Close Button (tap to dismiss)
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFE2E8F0).copy(alpha = 0.7f),
                            modifier = Modifier
                                .size(28.dp)
                                .clickable { onDismiss() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "✕",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF475569)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}



@Composable
internal fun VisitModeShareLocationCard(
    gpsLatitude: Double?,
    gpsLongitude: Double?,
    gpsAccuracyMeters: Float?,
    gpsBusy: Boolean,
    onRefreshGps: () -> Unit,
    isLocationShared: Boolean,
    visitNote: String,
    onToggleShare: () -> Unit,
    onNoteChanged: (String) -> Unit,
) {
    var isExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Row (Clickable to toggle collapse/uncollapse)
        Surface(
            onClick = { isExpanded = !isExpanded },
            shape = RoundedCornerShape(10.dp),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFEF3C7)),
                        contentAlignment = Alignment.Center
                    ) {
                        AttendanceIcon(AttendanceGlyph.Gps, Modifier.size(18.dp), Color(0xFFD97706))
                    }
                    Column {
                        Text(
                            "Mode Kunjungan Klien (Visit)",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.5.sp,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            if (isLocationShared) "Titik lokasi terkunci ✓" else "Absensi dinas luar • Tap untuk buka",
                            fontSize = 11.sp,
                            color = if (isLocationShared) Color(0xFF059669) else Color(0xFF64748B)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isLocationShared) Color(0xFFECFDF5) else Color(0xFFEFF6FF),
                        border = BorderStroke(0.5.dp, if (isLocationShared) Color(0xFF10B981) else Color(0xFF3B82F6))
                    ) {
                        Text(
                            if (isLocationShared) "TERKUNCI ✓" else "AKTIF",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isLocationShared) Color(0xFF059669) else Color(0xFF2563EB),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(0.5.dp, Color(0xFFE2E8F0))
                    ) {
                        Text(
                            if (isExpanded) "Tutup ▲" else "Buka ▼",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569),
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        if (isExpanded) {
            // Koordinat Titik GPS
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isLocationShared) Color(0xFFF0FDF4) else Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, if (isLocationShared) Color(0xFFBBF7D0) else Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Titik Latitude, Longitude", fontSize = 11.sp, color = Color(0xFF64748B))
                        Text(
                            if (gpsBusy) "Mencari sinyal GPS…"
                            else if (gpsLatitude != null && gpsLongitude != null)
                                String.format(java.util.Locale.US, "%.6f, %.6f", gpsLatitude, gpsLongitude)
                            else "Menunggu GPS…",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Akurasi Sensor", fontSize = 11.sp, color = Color(0xFF64748B))
                        Text(
                            if (gpsAccuracyMeters != null) "± ${gpsAccuracyMeters.toInt()} meter" else "-",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (gpsAccuracyMeters != null && gpsAccuracyMeters <= 50f) Color(0xFF059669) else Color(0xFFD97706)
                        )
                    }
                }
            }

            // Keterangan Kunjungan Opsional
            OutlinedTextField(
                value = visitNote,
                onValueChange = onNoteChanged,
                placeholder = { Text("Contoh: Kunjungan koordinasi ke Site Bitung", fontSize = 11.5.sp) },
                label = { Text("Keterangan Kunjungan (Audit HRD)", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp)
            )

            // Tombol Interaktif Share Lokasi Kunjungan
            Button(
                onClick = onToggleShare,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLocationShared) Color(0xFF059669) else Color(0xFF2563EB)
                ),
                modifier = Modifier.fillMaxWidth().height(42.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AttendanceIcon(
                        AttendanceGlyph.Gps,
                        Modifier.size(16.dp),
                        Color.White
                    )
                    Text(
                        if (isLocationShared) "✓ Titik Lokasi Kunjungan Terkunci (Sentuh untuk Buka)"
                        else "📍 Bagikan / Kunci Titik Lokasi Kunjungan",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            Text(
                "Titik koordinat dan keterangan kunjungan ini akan otomatis disertakan saat Anda menekan tombol MASUK / PULANG di bawah.",
                fontSize = 10.5.sp,
                color = Color(0xFF64748B),
                lineHeight = 14.sp
            )
        }
    }
}
