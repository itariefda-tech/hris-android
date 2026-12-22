package id.my.feira.app.hris.mobile.attendance

import android.Manifest
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.input.pointer.pointerInput
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.core.content.ContextCompat
import android.os.Build
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.feira.app.hris.mobile.R
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import id.my.feira.app.hris.mobile.sync.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/* -------------------------------------------------------------------------- */
/* 1. HALAMAN ANTREAN (Sinkronisasi Outbox Offline-to-Online)                 */
/* -------------------------------------------------------------------------- */
@Composable
internal fun AntreanPage(accountReference: String, onNavigate: (String) -> Unit) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    var rows by remember(accountReference) { mutableStateOf(emptyList<Pair<OutboxEventEntity, String>>()) }
    var isSyncing by remember(accountReference) { mutableStateOf(false) }
    var syncFeedback by remember(accountReference) { mutableStateOf<String?>(null) }
    val pendingCount = rows.count { it.first.state.isPending }
    val actionCount = rows.count { it.first.state.isTerminal && it.first.state != OutboxState.SYNCED }

    suspend fun readRows(): List<Pair<OutboxEventEntity, String>> = withContext(Dispatchers.IO) {
        val repository = OutboxRepository.from(context)
        repository.recent(accountReference).map { row ->
            row to runCatching { OutboxPayload.message(repository.decoded(row)) }
                .getOrDefault("Detail antrean tidak dapat dibuka.")
        }
    }

    LaunchedEffect(accountReference) {
        while (true) {
            rows = readRows()
            delay(2500)
        }
    }

    val syncTransition = rememberInfiniteTransition(label = "syncSpin")
    val syncRotation by if (isSyncing) {
        syncTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(animation = tween(800, easing = LinearEasing)),
            label = "syncRot"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Hero Sync Card
        AttendancePanel(warm = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("STATUS PENGIRIMAN", color = AttendanceColors.Gold, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 11.sp)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (pendingCount + actionCount > 0) Color(0xFFFEF3C7) else Color(0xFFD1FAE5)
                    ) {
                        Text(
                            when {
                                pendingCount > 0 -> "Menunggu Server"
                                actionCount > 0 -> "Perlu Tindakan"
                                rows.isEmpty() -> "Belum Ada Transaksi"
                                else -> "Semua Diterima ✓"
                            },
                            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            color = if (pendingCount + actionCount > 0) Color(0xFF92400E) else Color(0xFF065F46)
                        )
                    }
                }
                Text("Antrean Presensi Perangkat", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                Text(
                    "Bukti tersimpan di perangkat sampai ada hasil dari server. Presensi baru terkonfirmasi setelah berstatus Diterima Server.",
                    fontSize = 12.sp, color = AttendanceColors.Muted, lineHeight = 16.sp
                )

                // Metrik Row
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val syncedCount = rows.count { it.first.state == OutboxState.SYNCED }
                    MetricMiniCard("Tersinkron", "$syncedCount", Color(0xFF047857), Modifier.weight(1f))
                    MetricMiniCard("Menunggu", "$pendingCount", Color(0xFFB45309), Modifier.weight(1f))
                    MetricMiniCard("Perlu Tindakan", "$actionCount", Color(0xFFC5221F), Modifier.weight(1f))
                }

                // Sync Action Button
                Surface(
                    onClick = {
                        scope.launch {
                            isSyncing = true
                            syncFeedback = null
                            try {
                                val pending = withContext(Dispatchers.IO) {
                                    OutboxWorkScheduler(context).enqueue(accountReference, initialDelaySeconds = 5)
                                    MobileRuntime.from(context).attendanceDelivery.drain(accountReference, manual = true)
                                }
                                rows = readRows()
                                syncFeedback = if (pending)
                                    "Masih ada bukti menunggu. Periksa alasan dan jadwal percobaan pada transaksi."
                                else "Pemeriksaan selesai. Lihat hasil masing-masing transaksi di bawah."
                            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                syncFeedback = "Sinkronisasi belum selesai. Bukti tetap tersimpan; coba lagi."
                            } finally {
                                isSyncing = false
                            }
                        }
                    },
                    enabled = !isSyncing && pendingCount > 0,
                    shape = RoundedCornerShape(12.dp),
                    color = AttendanceColors.Teal,
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Row(
                        Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        AttendanceIcon(
                            AttendanceGlyph.Refresh,
                            Modifier.size(18.dp).graphicsLayer(rotationZ = syncRotation),
                            Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (isSyncing) "Memeriksa Pengiriman…" else "Sinkronkan Sekarang", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                syncFeedback?.let { Text(it, fontSize = 12.sp, color = AttendanceColors.Navy) }
                if (actionCount > 0) Text(
                    "Transaksi ditolak, konflik, atau kedaluwarsa perlu ditindaklanjuti sesuai pesan server; sinkronisasi ulang tidak mengubah hasilnya.",
                    fontSize = 12.sp, color = AttendanceColors.Muted,
                )
            }
        }

        // List Header
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Daftar Transaksi Antrean", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
            Text("${rows.size} Catatan", fontSize = 12.sp, color = AttendanceColors.Muted)
        }

        if (rows.isEmpty()) {
            AttendancePanel {
                Column(
                    Modifier.fillMaxWidth().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(36.dp), AttendanceColors.Teal.copy(alpha = 0.5f))
                    Text("Belum Ada Antrean", fontWeight = FontWeight.Bold, color = AttendanceColors.Navy, fontSize = 15.sp)
                    Text("Belum ada transaksi presensi yang tersimpan di perangkat ini.", fontSize = 12.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center)
                }
            }
        } else {
            rows.forEach { (entity, serverMsg) ->
                val isCheckin = entity.operationType.endsWith("checkin")
                val (badgeBg, badgeFg, statusLabel) = when (entity.state) {
                    OutboxState.SYNCED -> Triple(Color(0xFFE6F4EA), Color(0xFF137333), "Diterima Server ✓")
                    OutboxState.SYNCING -> Triple(Color(0xFFE0F2FE), Color(0xFF0284C7), "Mengirim…")
                    OutboxState.REJECTED -> Triple(Color(0xFFFCE8E6), Color(0xFFC5221F), "Ditolak")
                    OutboxState.CONFLICT -> Triple(Color(0xFFF3E8FD), Color(0xFF7627BB), "Konflik")
                    OutboxState.EXPIRED -> Triple(Color(0xFFFEF7E0), Color(0xFFB06000), "Kedaluwarsa")
                    OutboxState.RETRYING -> Triple(Color(0xFFFFF4E5), Color(0xFFB45309), "Menunggu Percobaan Ulang")
                    else -> Triple(Color(0xFFFFF4E5), Color(0xFFB45309), "Menunggu Pengiriman")
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                    shadowElevation = 1.5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    Modifier.size(32.dp).clip(RoundedCornerShape(8.dp))
                                        .background(if (isCheckin) Color(0xFFE6F4EA) else Color(0xFFE0F2FE)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AttendanceIcon(
                                        if (isCheckin) AttendanceGlyph.Enter else AttendanceGlyph.Exit,
                                        Modifier.size(18.dp),
                                        if (isCheckin) Color(0xFF137333) else AttendanceColors.Navy
                                    )
                                }
                                Column {
                                    Text(if (isCheckin) "Presensi Masuk" else "Presensi Pulang", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                                    Text(entity.clientEventId.take(16) + "…", fontSize = 10.sp, color = AttendanceColors.Muted)
                                }
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                Text(statusLabel, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = badgeFg)
                            }
                        }
                        if (serverMsg.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFF8FAFC), modifier = Modifier.fillMaxWidth()) {
                                Text(serverMsg, Modifier.padding(8.dp), fontSize = 11.sp, color = AttendanceColors.Navy)
                            }
                        }
                        if (entity.state == OutboxState.RETRYING) {
                            val retryAt = java.time.Instant.ofEpochMilli(entity.nextAttemptAtEpochMs)
                                .atZone(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd MMM HH:mm:ss"))
                            Text("Percobaan: ${entity.attemptCount} • Jadwal berikutnya paling cepat $retryAt",
                                fontSize = 11.sp, color = AttendanceColors.Muted)
                        }
                    }
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/* 2. HALAMAN JADWAL (Shift Aktif & Kalender Kerja Roster 10 Hari Real)       */
/* -------------------------------------------------------------------------- */
@Composable
internal fun JadwalPage(today: AttendanceTodayContext?, accountReference: String) {
    JadwalNotifPage(today = today, accountReference = accountReference, initialSubTab = "schedule")
}

@Composable
internal fun JadwalNotifPage(today: AttendanceTodayContext?, accountReference: String, initialSubTab: String = "schedule") {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }

    var activeSubTab by remember(initialSubTab) {
        mutableStateOf(
            when (initialSubTab.lowercase()) {
                "info_update", "notifikasi", "pemberitahuan" -> "info_update"
                "pengumuman", "announcements" -> "pengumuman"
                else -> "schedule"
            }
        )
    }

    // --- Schedule State ---
    var scheduleItems by remember { mutableStateOf<List<AttendanceScheduleItem>?>(null) }
    var scheduleCurrentPage by remember { mutableIntStateOf(0) }
    var isLoadingSchedule by remember { mutableStateOf(true) }
    var scheduleError by remember { mutableStateOf<String?>(null) }
    var isRefreshingSchedule by remember { mutableStateOf(false) }
    val todayKey = today?.date ?: LocalDate.now().toString()
    val currentDate = remember(todayKey) { runCatching { LocalDate.parse(todayKey) }.getOrDefault(LocalDate.now()) }

    fun loadSchedule() {
        scope.launch {
            isLoadingSchedule = scheduleItems == null
            isRefreshingSchedule = scheduleItems != null
            scheduleError = null
            val fromDate = currentDate.withDayOfMonth(1).toString()
            val toDate = currentDate.withDayOfMonth(currentDate.lengthOfMonth()).toString()
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.getSchedule(it.accessToken, it.deviceSessionId, fromDate, toDate)
                }
            }
            isLoadingSchedule = false
            isRefreshingSchedule = false
            when (result) {
                is MobileResult.Success -> {
                    scheduleItems = result.value
                    scheduleError = null
                    val todayIndex = result.value.indexOfFirst { it.date == todayKey }
                    scheduleCurrentPage = if (todayIndex >= 0) todayIndex / 10 else 0
                }
                is MobileResult.Failure -> { scheduleError = result.error.message }
            }
        }
    }

    // --- Notifications & Announcements State ---
    var filterUnreadOnly by remember { mutableStateOf(false) }
    var notifications by remember { mutableStateOf<List<AttendanceNotificationItem>?>(null) }
    var announcements by remember { mutableStateOf<List<AttendanceAnnouncementItem>?>(null) }
    var isLoadingNotifs by remember { mutableStateOf(false) }
    var notifErrorMessage by remember { mutableStateOf<String?>(null) }
    var notifFeedbackMessage by remember { mutableStateOf<String?>(null) }

    fun loadNotifsData() {
        scope.launch {
            isLoadingNotifs = true
            notifErrorMessage = null
            val notifResult = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.getNotifications(it.accessToken, it.deviceSessionId)
                }
            }
            val annResult = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.getAnnouncements(it.accessToken, it.deviceSessionId)
                }
            }
            isLoadingNotifs = false
            if (notifResult is MobileResult.Success) notifications = notifResult.value
            if (annResult is MobileResult.Success) announcements = annResult.value
            if (notifResult is MobileResult.Failure && annResult is MobileResult.Failure) {
                notifErrorMessage = notifResult.error.message
            }
        }
    }

    fun markNotifRead(item: AttendanceNotificationItem) {
        if (item.isRead) return
        notifications = notifications?.map { if (it.id == item.id) it.copy(isRead = true) else it }
        scope.launch(Dispatchers.IO) {
            runtime.auth.authorized(accountReference) {
                runtime.api.ackNotification(it.accessToken, it.deviceSessionId, item.id)
            }
        }
    }

    fun markAnnRead(item: AttendanceAnnouncementItem) {
        if (item.isRead) return
        announcements = announcements?.map { if (it.id == item.id) it.copy(isRead = true) else it }
        scope.launch(Dispatchers.IO) {
            runtime.auth.authorized(accountReference) {
                runtime.api.ackAnnouncement(it.accessToken, it.deviceSessionId, item.id)
            }
        }
    }

    fun markAllRead() {
        if (activeSubTab == "info_update") {
            notifications = notifications?.map { it.copy(isRead = true) }
            scope.launch {
                notifFeedbackMessage = "Menandai semua notifikasi telah dibaca..."
                withContext(Dispatchers.IO) {
                    runtime.auth.authorized(accountReference) {
                        runtime.api.ackAllNotifications(it.accessToken, it.deviceSessionId)
                    }
                }
                notifFeedbackMessage = "Semua notifikasi ditandai telah dibaca."
                delay(2000)
                notifFeedbackMessage = null
            }
        } else if (activeSubTab == "pengumuman") {
            val unread = announcements?.filter { !it.isRead }.orEmpty()
            announcements = announcements?.map { it.copy(isRead = true) }
            scope.launch {
                notifFeedbackMessage = "Menandai semua pengumuman telah dibaca..."
                withContext(Dispatchers.IO) {
                    unread.forEach { ann ->
                        runtime.auth.authorized(accountReference) {
                            runtime.api.ackAnnouncement(it.accessToken, it.deviceSessionId, ann.id)
                        }
                    }
                }
                notifFeedbackMessage = "Semua pengumuman ditandai telah dibaca."
                delay(2000)
                notifFeedbackMessage = null
            }
        }
    }

    LaunchedEffect(accountReference) {
        loadSchedule()
        loadNotifsData()
    }

    val unreadNotifCount = notifications?.count { !it.isRead } ?: 0
    val unreadAnnCount = announcements?.count { !it.isRead } ?: 0

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Sub-tab Selector
        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    onClick = { activeSubTab = "schedule" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "schedule") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Schedule", fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                            color = if (activeSubTab == "schedule") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "info_update" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "info_update") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text("Info Update", fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                            color = if (activeSubTab == "info_update") Color.White else AttendanceColors.Navy)
                        if (unreadNotifCount > 0) {
                            Spacer(Modifier.width(4.dp))
                            Surface(shape = CircleShape, color = if (activeSubTab == "info_update") Color.White else Color(0xFFEF4444)) {
                                Text("$unreadNotifCount", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold,
                                    color = if (activeSubTab == "info_update") AttendanceColors.Teal else Color.White,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                            }
                        }
                    }
                }
                Surface(
                    onClick = { activeSubTab = "pengumuman" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "pengumuman") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Text("Pengumuman", fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                            color = if (activeSubTab == "pengumuman") Color.White else AttendanceColors.Navy)
                        if (unreadAnnCount > 0) {
                            Spacer(Modifier.width(4.dp))
                            Surface(shape = CircleShape, color = if (activeSubTab == "pengumuman") Color.White else Color(0xFFEF4444)) {
                                Text("$unreadAnnCount", fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold,
                                    color = if (activeSubTab == "pengumuman") AttendanceColors.Teal else Color.White,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                            }
                        }
                    }
                }
            }
        }

        when (activeSubTab) {
            "schedule" -> {
                // Sub Header Bar: Shift Aktif Hari Ini (Decorated with SubHeaderAnimatedDecor)
                CoreTabSubHeaderBar(
                    tag = "SHIFT AKTIF HARI INI",
                    title = today?.shift?.name?.takeIf { it.isNotBlank() } ?: "Shift Reguler Kantor",
                    badgeText = when (today?.dutyStatus) {
                        DutyStatus.ON_DUTY -> "● Sedang Bekerja"
                        DutyStatus.SHIFT_CLOSED -> "● Shift Selesai"
                        else -> "● Siap Bekerja"
                    },
                    badgeColor = Color(0xFFFFE3A5),
                    badgeBgColor = Color.White.copy(alpha = 0.15f),
                    infoIcon = AttendanceGlyph.Clock,
                    infoText = "${today?.shift?.startTime?.take(5) ?: "09:00"} — ${today?.shift?.endTime?.take(5) ?: "17:30"} WIB",
                    siteName = today?.site?.name?.takeIf { it.isNotBlank() } ?: "Kantor Pusat Jakarta",
                )

                // Kalender Giliran Kerja 10 Hari
                AttendancePanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Jadwal shift kerja 1 periode", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AttendanceColors.Navy)
                            OutlinedButton(
                                onClick = { loadSchedule() },
                                enabled = !isLoadingSchedule && !isRefreshingSchedule,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                AttendanceIcon(AttendanceGlyph.Refresh, Modifier.size(14.dp), AttendanceColors.Navy)
                                Spacer(Modifier.width(4.dp))
                                Text(if (isRefreshingSchedule) "Memuat…" else "Refresh", fontSize = 11.sp)
                            }
                        }

                        if (isLoadingSchedule) {
                            Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AttendanceColors.Teal, modifier = Modifier.size(32.dp))
                            }
                        } else if (scheduleError != null && scheduleItems == null) {
                            Notice("Gagal memuat jadwal: $scheduleError", true)
                            OutlinedButton(onClick = { loadSchedule() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                Text("Coba Lagi", fontSize = 12.sp)
                            }
                        } else {
                            val list = scheduleItems ?: emptyList()
                            if (list.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AttendanceIcon(AttendanceGlyph.Calendar, Modifier.size(36.dp), AttendanceColors.Muted)
                                        Text("Belum Ada Roster Jadwal", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                                        Text(
                                            "Belum ada jadwal / roster kerja yang ditentukan untuk periode ini. Hubungi HRD atau operasional untuk penetapan shift Anda.",
                                            fontSize = 12.sp,
                                            color = AttendanceColors.Muted,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            } else {
                                val pageSize = 10
                                val totalPages = (list.size + pageSize - 1) / pageSize
                                val currentPage = scheduleCurrentPage.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
                                val visibleList = list.drop(currentPage * pageSize).take(pageSize)

                                visibleList.forEach { item ->
                                    val itemDate = runCatching { LocalDate.parse(item.date) }.getOrNull()
                                    val isToday = item.date == todayKey
                                    val isPast = itemDate?.isBefore(currentDate) ?: false
                                    val dayName = when (itemDate?.dayOfWeek?.value) {
                                        1 -> "Senin"; 2 -> "Selasa"; 3 -> "Rabu"; 4 -> "Kamis"; 5 -> "Jumat"; 6 -> "Sabtu"; else -> "Minggu"
                                    }
                                    val isOff = item.isOffDay || (item.shiftName?.lowercase()?.contains("libur") == true)
                                    val hasNoSchedule = item.shiftName.isNullOrBlank() && !item.isOffDay

                                    val badgeBg = when {
                                        isToday -> AttendanceColors.Teal
                                        isOff -> Color(0xFFEF4444)
                                        hasNoSchedule -> Color(0xFF94A3B8)
                                        isPast -> Color(0xFF94A3B8)
                                        else -> AttendanceColors.Navy
                                    }

                                    val pillBg = when {
                                        isToday -> Color(0xFFD1FAE5)
                                        isOff -> Color(0xFFFEE2E2)
                                        hasNoSchedule -> Color(0xFFF1F5F9)
                                        isPast -> Color(0xFFF1F5F9)
                                        else -> Color(0xFFE0E7FF)
                                    }

                                    val pillFg = when {
                                        isToday -> Color(0xFF065F46)
                                        isOff -> Color(0xFF991B1B)
                                        hasNoSchedule -> Color(0xFF64748B)
                                        isPast -> Color(0xFF475569)
                                        else -> Color(0xFF3730A3)
                                    }

                                    val pillText = when {
                                        isToday -> "Hari Ini"
                                        isOff -> "Off"
                                        hasNoSchedule -> "Kosong"
                                        isPast -> "Selesai"
                                        else -> "Siap"
                                    }

                                    val shiftTitle = when {
                                        isOff -> "Libur Kerja"
                                        item.shiftName?.isNotBlank() == true -> item.shiftName
                                        else -> "Belum Ada Jadwal"
                                    }

                                    val timeStr = when {
                                        isOff -> "Off Duty"
                                        !item.startTime.isNullOrBlank() && !item.endTime.isNullOrBlank() ->
                                            "${item.startTime.take(5)} - ${item.endTime.take(5)} WIB"
                                        hasNoSchedule -> "Shift belum ditentukan"
                                        else -> "09:00 - 17:30 WIB"
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isToday) Color(0xFFE8F5F4) else Color(0xFFF8FAFC),
                                        border = BorderStroke(1.dp, if (isToday) AttendanceColors.Teal else Color(0xFFE2E8F0)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = badgeBg
                                                ) {
                                                    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text(dayName.take(3).uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                        Text("${itemDate?.dayOfMonth ?: item.date.takeLast(2)}", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                                    }
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        shiftTitle,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp,
                                                        color = if (isPast && !isToday) AttendanceColors.Muted else AttendanceColors.Navy
                                                    )
                                                    Text(timeStr, fontSize = 13.sp, color = AttendanceColors.Muted)
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = pillBg
                                            ) {
                                                Text(
                                                    pillText,
                                                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                                    color = pillFg
                                                )
                                            }
                                        }
                                    }
                                }
                                
                                if (totalPages > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = { if (currentPage > 0) scheduleCurrentPage = currentPage - 1 },
                                            enabled = currentPage > 0
                                        ) {
                                            Text("Sebelumnya")
                                        }
                                        Text("Halaman ${currentPage + 1} dari $totalPages", fontSize = 12.sp, color = AttendanceColors.Navy)
                                        TextButton(
                                            onClick = { if (currentPage < totalPages - 1) scheduleCurrentPage = currentPage + 1 },
                                            enabled = currentPage < totalPages - 1
                                        ) {
                                            Text("Berikutnya")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "info_update", "pengumuman" -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Header Row & Mark All Read
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (!filterUnreadOnly) Color(0xFFE2E8F0) else Color.Transparent,
                                border = BorderStroke(0.5.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier.clickable { filterUnreadOnly = false }
                            ) {
                                Text("Semua", fontSize = 11.sp, fontWeight = if (!filterUnreadOnly) FontWeight.Bold else FontWeight.Normal,
                                    color = AttendanceColors.Navy, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (filterUnreadOnly) Color(0xFFE2E8F0) else Color.Transparent,
                                border = BorderStroke(0.5.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier.clickable { filterUnreadOnly = true }
                            ) {
                                Text("Belum Dibaca", fontSize = 11.sp, fontWeight = if (filterUnreadOnly) FontWeight.Bold else FontWeight.Normal,
                                    color = AttendanceColors.Navy, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                            }
                        }

                        val currentUnread = if (activeSubTab == "info_update") unreadNotifCount else unreadAnnCount
                        if (currentUnread > 0) {
                            Text("Tandai Semua Dibaca", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Teal,
                                modifier = Modifier.clickable { markAllRead() })
                        }
                    }

                    notifFeedbackMessage?.let { Notice(it, false) }
                    notifErrorMessage?.let { Notice(it, true) }

                    if (isLoadingNotifs && (notifications == null && announcements == null)) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AttendanceColors.Teal, modifier = Modifier.size(32.dp))
                        }
                    } else if (activeSubTab == "info_update") {
                        val list = notifications.orEmpty().filter { !filterUnreadOnly || !it.isRead }
                        if (list.isEmpty()) {
                            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AttendanceIcon(AttendanceGlyph.Bell, Modifier.size(32.dp), AttendanceColors.Muted)
                                    Text("Belum Ada Info Update", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = AttendanceColors.Navy)
                                    Text("Semua pemberitahuan aktivitas personal Anda akan tampil di sini.", fontSize = 11.5.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            list.forEach { item ->
                                val badgeColor = when (item.type.lowercase()) {
                                    "critical", "danger" -> Color(0xFFEF4444)
                                    "warning" -> Color(0xFFF59E0B)
                                    "success" -> Color(0xFF10B981)
                                    else -> AttendanceColors.Teal
                                }
                                val badgeBg = when (item.type.lowercase()) {
                                    "critical", "danger" -> Color(0xFFFEE2E2)
                                    "warning" -> Color(0xFFFEF3C7)
                                    "success" -> Color(0xFFD1FAE5)
                                    else -> Color(0xFFE0F2FE)
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (!item.isRead) Color(0xFFFAFDFF) else Color.White,
                                    border = if (!item.isRead) BorderStroke(1.5.dp, AttendanceColors.Teal.copy(alpha = 0.6f)) else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth().clickable { markNotifRead(item) }
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                                                    Text(item.type.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = badgeColor, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                                if (!item.isRead) {
                                                    Surface(shape = CircleShape, color = AttendanceColors.Teal) {
                                                        Text("BARU", fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                                    }
                                                }
                                            }
                                            Text(formatIndoDateTime(item.createdAt), fontSize = 10.sp, color = AttendanceColors.Muted)
                                        }
                                        Text(item.title, fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.SemiBold, fontSize = 13.5.sp, color = AttendanceColors.Navy)
                                        Text(item.message, fontSize = 11.5.sp, color = if (!item.isRead) AttendanceColors.Navy.copy(alpha = 0.85f) else AttendanceColors.Muted, lineHeight = 16.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        val list = announcements.orEmpty().filter { !filterUnreadOnly || !it.isRead }
                        if (list.isEmpty()) {
                            Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AttendanceIcon(AttendanceGlyph.Document, Modifier.size(32.dp), AttendanceColors.Muted)
                                    Text("Belum Ada Pengumuman", fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = AttendanceColors.Navy)
                                    Text("Pengumuman resmi dari manajemen perusahaan akan tampil di sini.", fontSize = 11.5.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            list.forEach { item ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (!item.isRead) Color(0xFFFAFDFF) else Color.White,
                                    border = if (!item.isRead) BorderStroke(1.5.dp, AttendanceColors.Teal.copy(alpha = 0.6f)) else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth().clickable { markAnnRead(item) }
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0E7FF)) {
                                                    Text(item.targetType.uppercase(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF3730A3), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                                if (item.isMandatory) {
                                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFFEE2E2)) {
                                                        Text("PENTING", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                    }
                                                }
                                                if (!item.isRead) {
                                                    Surface(shape = CircleShape, color = AttendanceColors.Teal) {
                                                        Text("BARU", fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                                    }
                                                }
                                            }
                                            Text(formatIndoDateTime(item.createdAt), fontSize = 10.sp, color = AttendanceColors.Muted)
                                        }
                                        Text(item.title, fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.SemiBold, fontSize = 13.5.sp, color = AttendanceColors.Navy)
                                        Text(item.message, fontSize = 11.5.sp, color = if (!item.isRead) AttendanceColors.Navy.copy(alpha = 0.85f) else AttendanceColors.Muted, lineHeight = 16.sp)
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

/* -------------------------------------------------------------------------- */
/* 3. HALAMAN IZIN & KOREKSI (3 Tab: Form Izin, Form Koreksi, Riwayat)        */
/* -------------------------------------------------------------------------- */
@Composable
internal fun KoreksiPage(
    accountReference: String,
    bulkRegularizationEnabled: Boolean = false,
    today: AttendanceTodayContext? = null,
) {
    IzinPage(
        accountReference = accountReference,
        initialSubTab = "form_koreksi",
        bulkRegularizationEnabled = bulkRegularizationEnabled,
        today = today,
    )
}

@Composable
internal fun IzinPage(
    accountReference: String,
    initialSubTab: String = "form_izin",
    leaveRequestEnabled: Boolean = true,
    leaveDisabledReason: String? = null,
    bulkRegularizationEnabled: Boolean = false,
    allowedLeaveTypes: List<Pair<String, String>> = emptyList(),
    today: AttendanceTodayContext? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }
    fun submission(path: String, key: String) = EmployeeRequestSubmission(
        load = { runtime.features.load(accountReference, key) },
        save = { runtime.features.save(accountReference, key, it) },
        send = { body -> runtime.auth.authorized(accountReference) {
            runtime.api.employeeRequest("POST", path, body, it.accessToken, it.deviceSessionId)
        } },
    )
    val leaveSubmission = remember(accountReference) { submission("/leave/requests", "pending:leave") }
    val regSubmission = remember(accountReference) { submission("/regularizations", "pending:regularization") }
    val bulkRegSubmission = remember(accountReference) { submission("/regularizations/bulk", "pending:bulk_regularization") }
    var pendingLeave by remember(accountReference) { mutableStateOf(runCatching { leaveSubmission.pending() }.getOrNull()) }
    var pendingReg by remember(accountReference) { mutableStateOf(runCatching { regSubmission.pending() }.getOrNull()) }
    var pendingBulkReg by remember(accountReference) { mutableStateOf(runCatching { bulkRegSubmission.pending() }.getOrNull()) }
    fun restoredDate(body: JSONObject?, key: String) = runCatching { LocalDate.parse(body?.optString(key)) }.getOrNull()

    var activeRegSubTab by remember { mutableStateOf("harian") } // "harian" | "bulk"
    var bulkDateFrom by remember(accountReference) { mutableStateOf(restoredDate(pendingBulkReg, "date_from") ?: LocalDate.now().minusDays(5)) }
    var bulkDateTo by remember(accountReference) { mutableStateOf(restoredDate(pendingBulkReg, "date_to") ?: LocalDate.now()) }
    var bulkReason by remember(accountReference) { mutableStateOf(pendingBulkReg?.optString("reason").orEmpty()) }
    val bulkRowsTimes = remember(accountReference) { mutableStateMapOf<LocalDate, Pair<String, String>>() }
    var isSubmittingBulk by remember { mutableStateOf(false) }
    var bulkFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var isBulkError by remember { mutableStateOf(false) }
    
    var activeSubTab by remember(initialSubTab) { 
        mutableStateOf(
            when (initialSubTab.lowercase()) {
                "form_koreksi", "koreksi", "form koreksi" -> "form_koreksi"
                "lembur", "overtime" -> "lembur"
                "riwayat" -> "riwayat"
                else -> "form_izin"
            }
        ) 
    }

    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd-MM-yyyy") }

    val defaultLeaveTypes = remember {
        listOf(
            "annual" to "Cuti",
            "sakit" to "Sakit",
            "izin" to "Izin",
            "special" to "Izin Khusus",
        )
    }
    val leaveTypes = if (allowedLeaveTypes.isNotEmpty()) allowedLeaveTypes else defaultLeaveTypes

    // --- State Form Izin ---
    var selectedLeaveType by remember(accountReference, leaveTypes) {
        val pendingType = pendingLeave?.optString("permission_type")
        val initialType = if (pendingType != null && leaveTypes.any { it.first == pendingType }) {
            pendingType
        } else {
            leaveTypes.firstOrNull()?.first ?: "annual"
        }
        mutableStateOf(initialType)
    }
    var selectedLeaveDateFrom by remember(accountReference) { mutableStateOf(restoredDate(pendingLeave, "date_from")) }
    var selectedLeaveDateTo by remember(accountReference) { mutableStateOf(restoredDate(pendingLeave, "date_to")) }
    val leaveDateFromDisplay = selectedLeaveDateFrom?.format(dateFormatter).orEmpty()
    val leaveDateToDisplay = selectedLeaveDateTo?.format(dateFormatter).orEmpty()
    var leaveReason by remember(accountReference) { mutableStateOf(pendingLeave?.optString("reason").orEmpty()) }
    var attachmentBase64 by remember(accountReference) { mutableStateOf(pendingLeave?.optString("attachment_base64")?.takeIf { it.isNotBlank() }) }
    var attachmentName by remember(accountReference) { mutableStateOf(attachmentBase64?.let { "Lampiran pengajuan tersimpan" }) }
    var isSubmittingLeave by remember { mutableStateOf(false) }
    var leaveFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var isLeaveError by remember { mutableStateOf(false) }

    // --- State Form Koreksi ---
    var selectedDirection by remember(accountReference) {
        val restoredType = pendingReg?.optString("regularization_type") ?: ""
        mutableStateOf(if (restoredType.endsWith("_out")) "out" else "in")
    }
    var selectedCondition by remember(accountReference) {
        val restoredType = pendingReg?.optString("regularization_type") ?: ""
        mutableStateOf(if (restoredType.startsWith("update_")) "correct" else "error")
    }
    var selectedReasonCode by remember(accountReference) { mutableStateOf("error_device") }
    var reasonMenuExpanded by remember { mutableStateOf(false) }
    var otherReasonDetail by remember(accountReference) { mutableStateOf("") }

    var selectedWorkDate by remember(accountReference) { mutableStateOf(restoredDate(pendingReg, "date")) }
    val workDateDisplay = selectedWorkDate?.format(dateFormatter).orEmpty()
    var actualTime by remember(accountReference) { mutableStateOf(pendingReg?.optString("time").orEmpty()) }
    var regAttachmentBase64 by remember(accountReference) { mutableStateOf(pendingReg?.optString("attachment_base64")?.takeIf { it.isNotBlank() }) }
    var regAttachmentName by remember(accountReference) { mutableStateOf(regAttachmentBase64?.let { "Lampiran pengajuan tersimpan" }) }
    var isSubmittingReg by remember { mutableStateOf(false) }
    var regFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var isRegError by remember { mutableStateOf(false) }
    val canEditLeave = leaveRequestEnabled && !isSubmittingLeave && pendingLeave == null
    val canEditReg = !isSubmittingReg && pendingReg == null

    // --- State Riwayat Gabungan ---
    var historyFilter by remember { mutableStateOf("all") } // "all" | "leave" | "overtime" | "reg"
    var leaveHistory by remember(accountReference) { mutableStateOf<List<AttendanceLeaveItem>?>(null) }
    var regHistory by remember(accountReference) { mutableStateOf<List<AttendanceRegularizationItem>?>(null) }
    var overtimeHistory by remember(accountReference) { mutableStateOf<List<OvertimeAuthorizationItem>?>(null) }
    var isLoadingHistory by remember { mutableStateOf(false) }
    var historyError by remember { mutableStateOf<String?>(null) }

    fun pickDate(initialDate: LocalDate?, onDatePicked: (LocalDate) -> Unit) {
        val base = initialDate ?: LocalDate.now()
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth -> onDatePicked(LocalDate.of(year, month + 1, dayOfMonth)) },
            base.year, base.monthValue - 1, base.dayOfMonth
        ).show()
    }

    fun pickTime(initialTimeStr: String, onTimePicked: (String) -> Unit) {
        val parts = initialTimeStr.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 30
        TimePickerDialog(context, { _, h, m -> onTimePicked("%02d:%02d".format(h, m)) }, hour, minute, true).show()
    }

    fun loadHistory() {
        if (isLoadingHistory) return
        isLoadingHistory = true
        scope.launch {
            historyError = null
            val leaveResult = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) { runtime.api.getLeaveRequests(it.accessToken, it.deviceSessionId) }
            }
            val regResult = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) { runtime.api.getRegularizations(it.accessToken, it.deviceSessionId) }
            }
            val otResult = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) { runtime.api.employeeRequest("GET", "/overtime/authorizations?limit=30", null, it.accessToken, it.deviceSessionId) }
            }
            isLoadingHistory = false
            if (leaveResult is MobileResult.Success) leaveHistory = leaveResult.value
            if (regResult is MobileResult.Success) regHistory = regResult.value
            if (otResult is MobileResult.Success) overtimeHistory = parseOvertimeHistory(otResult.value)
            historyError = listOfNotNull(
                (leaveResult as? MobileResult.Failure)?.let { "Riwayat izin: ${it.error.message}" },
                (regResult as? MobileResult.Failure)?.let { "Riwayat koreksi: ${it.error.message}" },
                (otResult as? MobileResult.Failure)?.let { "Riwayat lembur: ${it.error.message}" },
            ).joinToString("\n").takeIf { it.isNotBlank() }
        }
    }

    LaunchedEffect(activeSubTab) {
        if (activeSubTab == "riwayat" && (leaveHistory == null || regHistory == null || overtimeHistory == null)) {
            loadHistory()
        }
    }

    val leaveCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            val bytes = stream.toByteArray()
            if (bytes.size <= 2 * 1024 * 1024) {
                attachmentBase64 = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                attachmentName = "Foto Kamera (${bytes.size / 1024} KB) ✓"
                leaveFeedbackMessage = null
            } else {
                leaveFeedbackMessage = "Ukuran foto melebihi 2 MB."
                isLeaveError = true
            }
        }
    }

    val leaveCameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            leaveCameraLauncher.launch(null)
        } else {
            leaveFeedbackMessage = "Izin kamera diperlukan untuk mengambil foto bukti."
            isLeaveError = true
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            input.readRequestAttachment()
                        }
                    } ?: error("Gagal membaca dokumen.")
                    require(bytes.size <= 2 * 1024 * 1024) { "Ukuran dokumen maksimal 2 MB." }
                    val mime = context.contentResolver.getType(uri) ?: "application/pdf"
                    attachmentBase64 = "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                    attachmentName = "Dokumen terlampir (${bytes.size / 1024} KB) ✓"
                    leaveFeedbackMessage = null
                } catch (e: Exception) {
                    leaveFeedbackMessage = e.message ?: "Lampiran tidak dapat dibaca."
                    isLeaveError = true
                }
            }
        }
    }

    val regCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, stream)
            val bytes = stream.toByteArray()
            if (bytes.size <= 2 * 1024 * 1024) {
                regAttachmentBase64 = "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                regAttachmentName = "Foto Kamera (${bytes.size / 1024} KB) ✓"
                regFeedbackMessage = null
            } else {
                regFeedbackMessage = "Ukuran foto melebihi 2 MB."
                isRegError = true
            }
        }
    }

    val regCameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            regCameraLauncher.launch(null)
        } else {
            regFeedbackMessage = "Izin kamera diperlukan untuk mengambil foto bukti."
            isRegError = true
        }
    }

    val regFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            input.readRequestAttachment()
                        }
                    } ?: error("Gagal membaca dokumen.")
                    require(bytes.size <= 2 * 1024 * 1024) { "Ukuran dokumen maksimal 2 MB." }
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    regAttachmentBase64 = "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                    regAttachmentName = "Dokumen terlampir (${bytes.size / 1024} KB) ✓"
                    regFeedbackMessage = null
                } catch (e: Exception) {
                    regFeedbackMessage = e.message ?: "Lampiran tidak dapat dibaca."
                    isRegError = true
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Sub Header Bar for Core Tab: Izin (Only on main Form Izin page)
        if (activeSubTab == "form_izin") {
            CoreTabSubHeaderBar(
                tag = "PERMOHONAN & PENGAJUAN",
                title = "Izin, Sakit & Regulasi",
                badgeText = "● Layanan Mandiri",
                badgeColor = Color(0xFFFFD452),
                badgeBgColor = Color(0xFFD97706).copy(alpha = 0.25f),
                infoIcon = AttendanceGlyph.Document,
                infoText = "Form Elektronik Karyawan",
                siteName = today?.site?.name?.takeIf { it.isNotBlank() } ?: "Kantor Pusat Jakarta",
            )
        }

        // Sub-tab Selector 4 Tab
        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    onClick = { activeSubTab = "form_izin" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "form_izin") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Form Izin", fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            color = if (activeSubTab == "form_izin") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "lembur" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "lembur") AttendanceColors.Navy else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Lembur", fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            color = if (activeSubTab == "lembur") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "form_koreksi" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "form_koreksi") AttendanceColors.Navy else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Koreksi", fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            color = if (activeSubTab == "form_koreksi") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "riwayat" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "riwayat") AttendanceColors.Navy else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Riwayat", fontWeight = FontWeight.Bold, fontSize = 12.sp,
                            color = if (activeSubTab == "riwayat") Color.White else AttendanceColors.Navy)
                    }
                }
            }
        }

        when (activeSubTab) {
            "lembur" -> {
                OvertimeSection(
                    accountReference = accountReference,
                    today = today,
                    showHistory = false,
                    onSubmitted = { loadHistory() },
                )
            }
            "form_izin" -> {
                AttendancePanel(warm = true) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Permohonan Izin / Cuti Kerja", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = AttendanceColors.Navy)
                        Text("Pilih jenis izin, tentukan periode tanggal, dan sertakan surat pendukung bila diperlukan.", fontSize = 12.sp, color = AttendanceColors.Muted)
                        if (!leaveRequestEnabled) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    "Pengajuan izin/cuti sedang dinonaktifkan oleh perusahaan" +
                                        (leaveDisabledReason?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "."),
                                    color = AttendanceColors.Muted,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        Text("Jenis Izin / Ketidakhadiran", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                        if (leaveTypes.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFEF2F2),
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Tidak ada jenis izin/cuti yang diaktifkan untuk akun Anda oleh perusahaan.",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFFDC2626),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                leaveTypes.forEach { (id, label) ->
                                val isSelected = selectedLeaveType == id
                                Surface(
                                    onClick = { selectedLeaveType = id },
                                    enabled = canEditLeave,
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (!canEditLeave) Color(0xFFF1F5F9) else if (isSelected) AttendanceColors.Navy else Color.White,
                                    border = BorderStroke(1.dp, if (isSelected) AttendanceColors.Navy else Color(0xFFCBD5E1))
                                ) {
                                    Text(
                                        label,
                                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (!canEditLeave) AttendanceColors.Muted else if (isSelected) Color.White else AttendanceColors.Navy
                                    )
                                }
                            }
                        }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = leaveDateFromDisplay,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Tgl Mulai", fontSize = 11.sp) },
                                    placeholder = { Text("09-09-2026", fontSize = 12.sp) },
                                    trailingIcon = { AttendanceIcon(AttendanceGlyph.Calendar, Modifier.size(16.dp), AttendanceColors.Navy) },
                                    enabled = canEditLeave,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                                Box(modifier = Modifier.matchParentSize().clickable(enabled = canEditLeave) { pickDate(selectedLeaveDateFrom) { selectedLeaveDateFrom = it } })
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = leaveDateToDisplay,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Tgl Selesai", fontSize = 11.sp) },
                                    placeholder = { Text("09-09-2026", fontSize = 12.sp) },
                                    trailingIcon = { AttendanceIcon(AttendanceGlyph.Calendar, Modifier.size(16.dp), AttendanceColors.Navy) },
                                    enabled = canEditLeave,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                                Box(modifier = Modifier.matchParentSize().clickable(enabled = canEditLeave) { pickDate(selectedLeaveDateTo ?: selectedLeaveDateFrom) { selectedLeaveDateTo = it } })
                            }
                        }

                        OutlinedTextField(
                            value = leaveReason,
                            onValueChange = { if (it.length <= 2000) leaveReason = it },
                            enabled = canEditLeave,
                            label = { Text("Alasan Lengkap Pengajuan", fontSize = 12.sp) },
                            placeholder = { Text("Contoh: Menghadiri urusan keluarga penting di luar kota.", fontSize = 12.sp) },
                            modifier = Modifier.fillMaxWidth().height(90.dp),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Bukti / Surat Pendukung", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                                Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFF1F5F9)) {
                                    Text("Opsional", fontSize = 9.5.sp, color = AttendanceColors.Muted, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                            if (attachmentName != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFECFDF5),
                                    border = BorderStroke(1.dp, Color(0xFF10B981)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            AttendanceIcon(AttendanceGlyph.Document, Modifier.size(16.dp), Color(0xFF047857))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                attachmentName ?: "Dokumen terlampir",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF047857)
                                            )
                                        }
                                        Text(
                                            "Hapus",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFDC2626),
                                            modifier = Modifier.clickable(enabled = canEditLeave) {
                                                attachmentBase64 = null
                                                attachmentName = null
                                            }
                                        )
                                    }
                                }
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        onClick = {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                                leaveCameraLauncher.launch(null)
                                            } else {
                                                leaveCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        },
                                        enabled = canEditLeave,
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFF1F5F9),
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                        modifier = Modifier.weight(1f).height(42.dp)
                                    ) {
                                        Row(
                                            Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(15.dp), AttendanceColors.Navy)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Ambil Foto", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                        }
                                    }
                                    Surface(
                                        onClick = { filePicker.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) },
                                        enabled = canEditLeave,
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFF1F5F9),
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                        modifier = Modifier.weight(1f).height(42.dp)
                                    ) {
                                        Row(
                                            Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            AttendanceIcon(AttendanceGlyph.Document, Modifier.size(15.dp), AttendanceColors.Navy)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Unggah File", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                        }
                                    }
                                }
                            }
                        }

                        leaveFeedbackMessage?.let { Notice(it, isLeaveError) }
                        if (pendingLeave != null) Notice("Hasil pengiriman belum pasti. Periksa / kirim ulang pengajuan yang sama.", true)

                        Button(
                            onClick = {
                                if (isSubmittingLeave) return@Button
                                if (selectedLeaveDateFrom == null || leaveReason.isBlank()) {
                                    leaveFeedbackMessage = "Harap tentukan tanggal mulai dan alasan pengajuan."
                                    isLeaveError = true
                                    return@Button
                                }
                                if (selectedLeaveDateTo != null && selectedLeaveDateTo!! < selectedLeaveDateFrom!!) {
                                    leaveFeedbackMessage = "Tanggal selesai harus sama atau setelah tanggal mulai."
                                    isLeaveError = true
                                    return@Button
                                }
                                val body = JSONObject().apply {
                                    put("permission_type", selectedLeaveType)
                                    put("date_from", selectedLeaveDateFrom.toString())
                                    put("date_to", (selectedLeaveDateTo ?: selectedLeaveDateFrom).toString())
                                    put("reason", leaveReason.trim())
                                    attachmentBase64?.let { put("attachment_base64", it) }
                                }
                                isSubmittingLeave = true
                                isLeaveError = false
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        leaveSubmission.submit(body)
                                    }
                                    pendingLeave = runCatching { leaveSubmission.pending() }.getOrElse { body }
                                    isSubmittingLeave = false
                                    when (result) {
                                        is MobileResult.Success -> {
                                            leaveFeedbackMessage = "Pengajuan #${result.value.optLong("id")} diterima HRIS dan menunggu keputusan."
                                            isLeaveError = false
                                            selectedLeaveDateFrom = null
                                            selectedLeaveDateTo = null
                                            leaveReason = ""
                                            attachmentBase64 = null
                                            attachmentName = null
                                            loadHistory()
                                        }
                                        is MobileResult.Failure -> {
                                            leaveFeedbackMessage = result.error.message
                                            isLeaveError = true
                                        }
                                    }
                                }
                            },
                            enabled = canEditLeave,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(if (isSubmittingLeave) "Mengirimkan…" else if (pendingLeave != null) "Periksa / kirim ulang" else "Kirim Pengajuan Izin", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
            "form_koreksi" -> {
                AttendancePanel(warm = true) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Sub-tab: Perbaikan Harian | Perbaikan Bulk (Khusus akun dengan capability)
                        if (bulkRegularizationEnabled) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                            ) {
                                Row(Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf("harian" to "Perbaikan Harian", "bulk" to "Perbaikan Bulk").forEach { (mode, label) ->
                                        val isSelected = activeRegSubTab == mode
                                        Surface(
                                            onClick = { activeRegSubTab = mode },
                                            shape = RoundedCornerShape(9.dp),
                                            color = if (isSelected) Color(0xFFEA580C) else Color.Transparent,
                                            modifier = Modifier.weight(1f).height(38.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    label,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (isSelected) Color.White else AttendanceColors.Navy
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (activeRegSubTab == "harian") {
                        // Arah Presensi Toggle (In vs Out)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Arah Presensi", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("in" to "Masuk (In)", "out" to "Pulang (Out)").forEach { (dir, label) ->
                                    val isSelected = selectedDirection == dir
                                    Surface(
                                        onClick = { selectedDirection = dir },
                                        enabled = canEditReg,
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) AttendanceColors.Navy else Color.White,
                                        border = BorderStroke(1.dp, if (isSelected) AttendanceColors.Navy else Color(0xFFCBD5E1)),
                                        modifier = Modifier.weight(1f).height(42.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                label,
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) Color.White else AttendanceColors.Navy
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Kondisi Presensi Radio Toggle (Error vs Koreksi) - Pure Radio Style without Button Container
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Kondisi Presensi", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                listOf(
                                    "error" to "Error (Belum submit)",
                                    "correct" to "Koreksi (Sudah submit)"
                                ).forEach { (cond, label) ->
                                    val isSelected = selectedCondition == cond
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(enabled = canEditReg) { selectedCondition = cond }
                                            .padding(vertical = 8.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        // Radio Circle Indicator
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .clip(CircleShape)
                                                .border(2.dp, if (isSelected) AttendanceColors.Teal else Color(0xFF94A3B8), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(AttendanceColors.Teal)
                                                )
                                            }
                                        }
                                        Text(
                                            label,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) AttendanceColors.Navy else Color(0xFF475569),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Dynamic Guidance Hint
                        val currentComputedType = resolveRegularizationType(selectedDirection, selectedCondition)
                        val dynamicHint = when (currentComputedType) {
                            "missing_checkin" -> "Error-In: Belum/gagal check-in masuk hari ini karena kendala aplikasi/perangkat atau terlupa. Jam yang diajukan akan menjadi jam masuk Anda."
                            "missing_checkout" -> "Error-Out: Belum/gagal check-out pulang hari ini karena kendala aplikasi/perangkat atau terlupa. Jam yang diajukan akan menjadi jam pulang Anda."
                            "update_checkin" -> "Correct-In: Sudah pernah check-in sebelumnya, namun jam masuk tercatat keliru. Jam yang diajukan akan mengoreksi jam masuk tersebut."
                            else -> "Correct-Out: Sudah pernah check-out sebelumnya, namun jam pulang tercatat keliru. Jam yang diajukan akan mengoreksi jam pulang tersebut."
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AttendanceColors.Teal.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, AttendanceColors.Teal.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(16.dp), AttendanceColors.Teal)
                                Text(dynamicHint, fontSize = 11.5.sp, color = AttendanceColors.Navy, lineHeight = 16.sp)
                            }
                        }

                        // Tanggal & Jam Presensi
                        Text("Tanggal & Jam Presensi", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(modifier = Modifier.weight(1.3f)) {
                                OutlinedTextField(
                                    value = workDateDisplay,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Tanggal", fontSize = 11.sp) },
                                    placeholder = { Text("01-10-2026", fontSize = 12.sp) },
                                    trailingIcon = { AttendanceIcon(AttendanceGlyph.Calendar, Modifier.size(16.dp), AttendanceColors.Navy) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                                Box(modifier = Modifier.matchParentSize().clickable(enabled = canEditReg) { pickDate(selectedWorkDate) { selectedWorkDate = it } })
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedTextField(
                                    value = actualTime,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Jam", fontSize = 11.sp) },
                                    placeholder = { Text("08:00", fontSize = 12.sp) },
                                    trailingIcon = { AttendanceIcon(AttendanceGlyph.Clock, Modifier.size(16.dp), AttendanceColors.Navy) },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                                Box(modifier = Modifier.matchParentSize().clickable(enabled = canEditReg) { pickTime(actualTime) { actualTime = it } })
                            }
                        }

                        // Dropdown Menu Alasan Perbaikan Presensi
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Alasan Perbaikan Presensi", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                            val currentReasonObj = STANDARDIZED_REGULARIZATION_REASONS.find { it.code == selectedReasonCode }
                                ?: STANDARDIZED_REGULARIZATION_REASONS.first()
                            Box(modifier = Modifier.fillMaxWidth()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    onClick = { if (canEditReg) reasonMenuExpanded = true },
                                    enabled = canEditReg
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(verticalArrangement = Arrangement.Center) {
                                            Text(currentReasonObj.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                            Text(currentReasonObj.description, fontSize = 10.5.sp, color = AttendanceColors.Muted)
                                        }
                                        Text("▼", fontSize = 11.sp, color = AttendanceColors.Muted)
                                    }
                                }
                                DropdownMenu(
                                    expanded = reasonMenuExpanded,
                                    onDismissRequest = { reasonMenuExpanded = false }
                                ) {
                                    STANDARDIZED_REGULARIZATION_REASONS.forEach { reasonItem ->
                                        val isItemActive = reasonItem.code == selectedReasonCode
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(
                                                        reasonItem.label,
                                                        fontSize = 13.sp,
                                                        fontWeight = if (isItemActive) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isItemActive) AttendanceColors.Teal else AttendanceColors.Navy
                                                    )
                                                    Text(reasonItem.description, fontSize = 11.sp, color = AttendanceColors.Muted)
                                                }
                                            },
                                            onClick = {
                                                selectedReasonCode = reasonItem.code
                                                reasonMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            if (selectedReasonCode == "other") {
                                OutlinedTextField(
                                    value = otherReasonDetail,
                                    onValueChange = { if (it.length <= 2000) otherReasonDetail = it },
                                    enabled = canEditReg,
                                    label = { Text("Keterangan Alasan Lainnya (Wajib Diisi)", fontSize = 11.5.sp) },
                                    placeholder = { Text("Tuliskan secara jelas kendala yang dialami...", fontSize = 12.sp) },
                                    modifier = Modifier.fillMaxWidth().height(90.dp),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }

                        // Bukti Pendukung Koreksi (Opsional / Penguat)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Bukti Pendukung (Opsional)", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                                Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFF1F5F9)) {
                                    Text("Penguat", fontSize = 9.5.sp, color = AttendanceColors.Muted, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                            if (regAttachmentName != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFECFDF5),
                                    border = BorderStroke(1.dp, Color(0xFF10B981)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            AttendanceIcon(AttendanceGlyph.Document, Modifier.size(16.dp), Color(0xFF047857))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                regAttachmentName ?: "Bukti terlampir",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color(0xFF047857)
                                            )
                                        }
                                        Text(
                                            "Hapus",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFDC2626),
                                            modifier = Modifier.clickable(enabled = canEditReg) {
                                                regAttachmentBase64 = null
                                                regAttachmentName = null
                                            }
                                        )
                                    }
                                }
                            } else {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Surface(
                                        onClick = {
                                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                                regCameraLauncher.launch(null)
                                            } else {
                                                regCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                            }
                                        },
                                        enabled = canEditReg,
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFF1F5F9),
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                        modifier = Modifier.weight(1f).height(42.dp)
                                    ) {
                                        Row(
                                            Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(15.dp), AttendanceColors.Navy)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Ambil Foto", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                        }
                                    }
                                    Surface(
                                        onClick = { regFilePicker.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) },
                                        enabled = canEditReg,
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFF1F5F9),
                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                        modifier = Modifier.weight(1f).height(42.dp)
                                    ) {
                                        Row(
                                            Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            AttendanceIcon(AttendanceGlyph.Document, Modifier.size(15.dp), AttendanceColors.Navy)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Unggah File", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                        }
                                    }
                                }
                            }
                        }

                        regFeedbackMessage?.let { Notice(it, isRegError) }
                        if (pendingReg != null) Notice("Hasil pengiriman belum pasti. Periksa / kirim ulang pengajuan yang sama.", true)

                        Button(
                            onClick = {
                                if (isSubmittingReg) return@Button
                                val targetType = resolveRegularizationType(selectedDirection, selectedCondition)
                                val targetReason = formatStandardizedReason(selectedReasonCode, otherReasonDetail)

                                if (selectedWorkDate == null || actualTime.isBlank()) {
                                    regFeedbackMessage = "Lengkapi tanggal dan jam kehadiran."
                                    isRegError = true
                                    return@Button
                                }
                                if (selectedReasonCode == "other" && otherReasonDetail.trim().isBlank()) {
                                    regFeedbackMessage = "Keterangan alasan lainnya wajib diisi."
                                    isRegError = true
                                    return@Button
                                }

                                val body = JSONObject().apply {
                                    put("regularization_type", targetType)
                                    put("date", selectedWorkDate.toString())
                                    put("time", actualTime)
                                    put("reason", targetReason)
                                    regAttachmentBase64?.let { put("attachment_base64", it) }
                                }
                                isSubmittingReg = true
                                isRegError = false
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        regSubmission.submit(body)
                                    }
                                    pendingReg = runCatching { regSubmission.pending() }.getOrElse { body }
                                    isSubmittingReg = false
                                    when (result) {
                                        is MobileResult.Success -> {
                                            regFeedbackMessage = "Pengajuan #${result.value.optLong("id")} diterima HRIS dan menunggu keputusan."
                                            isRegError = false
                                            selectedWorkDate = null
                                            actualTime = ""
                                            otherReasonDetail = ""
                                            selectedReasonCode = "error_device"
                                            regAttachmentBase64 = null
                                            regAttachmentName = null
                                            loadHistory()
                                        }
                                        is MobileResult.Failure -> {
                                            regFeedbackMessage = result.error.message
                                            isRegError = true
                                        }
                                    }
                                }
                            },
                            enabled = !isSubmittingReg,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Navy),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text(
                                if (isSubmittingReg) "Memproses…"
                                else if (pendingReg != null) "Periksa / kirim ulang"
                                else "Kirim Perbaikan Kehadiran",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        } else {
                            // FORM PERBAIKAN BULK
                            // Tanggal Mulai dan Sampai Tanggal
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Tanggal Mulai", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = bulkDateFrom.format(dateFormatter),
                                            onValueChange = {},
                                            readOnly = true,
                                            enabled = !isSubmittingBulk,
                                            trailingIcon = {
                                                AttendanceIcon(AttendanceGlyph.Calendar, Modifier.size(16.dp), AttendanceColors.Navy)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp),
                                            singleLine = true
                                        )
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clickable(enabled = !isSubmittingBulk) {
                                                    pickDate(bulkDateFrom) { picked ->
                                                        bulkDateFrom = picked
                                                    }
                                                }
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Sampai Tanggal", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = bulkDateTo.format(dateFormatter),
                                            onValueChange = {},
                                            readOnly = true,
                                            enabled = !isSubmittingBulk,
                                            trailingIcon = {
                                                AttendanceIcon(AttendanceGlyph.Calendar, Modifier.size(16.dp), AttendanceColors.Navy)
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp),
                                            singleLine = true
                                        )
                                        Box(
                                            modifier = Modifier
                                                .matchParentSize()
                                                .clickable(enabled = !isSubmittingBulk) {
                                                    pickDate(bulkDateTo) { picked ->
                                                        bulkDateTo = picked
                                                    }
                                                }
                                        )
                                    }
                                }
                            }

                            // Day Count Calculation & Bounds Check (Max 31 days / 1 pay period)
                            val isDateOrderInvalid = bulkDateFrom.isAfter(bulkDateTo)
                            val daysCount = if (isDateOrderInvalid) 0 else java.time.temporal.ChronoUnit.DAYS.between(bulkDateFrom, bulkDateTo).toInt() + 1
                            val isRangeExceeded = daysCount > 31

                            if (isDateOrderInvalid) {
                                Notice("Tanggal mulai tidak boleh lebih besar dari tanggal selesai.", error = true)
                            } else if (isRangeExceeded) {
                                Notice("Rentang pengajuan maksimal 31 hari (1 periode gaji). Saat ini terpilih $daysCount hari.", error = true)
                            } else {
                                // Bar Info & Quick Fill Button
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0F2FE)) {
                                        Text(
                                            "Total: $daysCount Hari Kerja",
                                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0369A1)
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            for (i in 0 until minOf(daysCount, 31)) {
                                                val d = bulkDateFrom.plusDays(i.toLong())
                                                bulkRowsTimes[d] = "08:00" to "17:00"
                                            }
                                        },
                                        enabled = !isSubmittingBulk,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Set Standar (08:00–17:00)", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                // Auto-generated Dynamic Daily Rows
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (i in 0 until minOf(daysCount, 31)) {
                                        val rowDate = bulkDateFrom.plusDays(i.toLong())
                                        val times = bulkRowsTimes[rowDate] ?: ("08:00" to "17:00")
                                        val dayName = rowDate.format(DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.forLanguageTag("id-ID")))
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFFF8FAFC),
                                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Text(dayName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    // In Time Picker
                                                    Surface(
                                                        onClick = {
                                                            if (!isSubmittingBulk) {
                                                                pickTime(times.first) { newTime ->
                                                                    bulkRowsTimes[rowDate] = newTime to times.second
                                                                }
                                                            }
                                                        },
                                                        enabled = !isSubmittingBulk,
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color.White,
                                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                                        modifier = Modifier.weight(1f).height(38.dp)
                                                    ) {
                                                        Row(
                                                            Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text("Masuk:", fontSize = 11.sp, color = AttendanceColors.Muted)
                                                            Text(times.first, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF047857))
                                                        }
                                                    }
                                                    // Out Time Picker
                                                    Surface(
                                                        onClick = {
                                                            if (!isSubmittingBulk) {
                                                                pickTime(times.second) { newTime ->
                                                                    bulkRowsTimes[rowDate] = times.first to newTime
                                                                }
                                                            }
                                                        },
                                                        enabled = !isSubmittingBulk,
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color.White,
                                                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                                        modifier = Modifier.weight(1f).height(38.dp)
                                                    ) {
                                                        Row(
                                                            Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text("Pulang:", fontSize = 11.sp, color = AttendanceColors.Muted)
                                                            Text(times.second, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Field Catatan
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Catatan / Alasan Pengajuan", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                                    OutlinedTextField(
                                        value = bulkReason,
                                        onValueChange = { if (it.length <= 2000) bulkReason = it },
                                        enabled = !isSubmittingBulk,
                                        placeholder = { Text("Tuliskan catatan pengajuan kehadiran berhari-hari...", fontSize = 12.sp) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth().height(90.dp)
                                    )
                                }

                                bulkFeedbackMessage?.let { Notice(it, isBulkError) }
                                if (pendingBulkReg != null) Notice("Hasil pengiriman sebelumnya belum pasti. Periksa / kirim ulang pengajuan yang sama.", true)

                                // Button Pengajuan Bulk
                                Button(
                                    onClick = {
                                        if (isSubmittingBulk) return@Button
                                        if (bulkReason.trim().isBlank()) {
                                            bulkFeedbackMessage = "Catatan / alasan pengajuan wajib diisi."
                                            isBulkError = true
                                            return@Button
                                        }
                                        val jsonRows = JSONArray().apply {
                                            for (i in 0 until daysCount) {
                                                val d = bulkDateFrom.plusDays(i.toLong())
                                                val times = bulkRowsTimes[d] ?: ("08:00" to "17:00")
                                                put(JSONObject().apply {
                                                    put("date", d.toString())
                                                    put("checkin", times.first)
                                                    put("checkout", times.second)
                                                })
                                            }
                                        }
                                        val body = JSONObject().apply {
                                            put("date_from", bulkDateFrom.toString())
                                            put("date_to", bulkDateTo.toString())
                                            put("reason", bulkReason.trim())
                                            put("rows", jsonRows)
                                        }
                                        isSubmittingBulk = true
                                        isBulkError = false
                                        scope.launch {
                                            val result = withContext(Dispatchers.IO) {
                                                bulkRegSubmission.submit(body)
                                            }
                                            pendingBulkReg = runCatching { bulkRegSubmission.pending() }.getOrElse { body }
                                            isSubmittingBulk = false
                                            when (result) {
                                                is MobileResult.Success -> {
                                                    bulkFeedbackMessage = "Pengajuan kehadiran bulk (${result.value.optInt("days_count", daysCount)} hari) berhasil dikirim untuk persetujuan."
                                                    isBulkError = false
                                                    bulkReason = ""
                                                    loadHistory()
                                                }
                                                is MobileResult.Failure -> {
                                                    bulkFeedbackMessage = result.error.message
                                                    isBulkError = true
                                                }
                                            }
                                        }
                                    },
                                    enabled = !isSubmittingBulk && daysCount in 1..31,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Navy),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text(
                                        if (isSubmittingBulk) "Memproses…"
                                        else if (pendingBulkReg != null) "Periksa / kirim ulang pengajuan"
                                        else "Kirim Pengajuan Bulk ($daysCount Hari)",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
            "riwayat" -> {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Header & Filter Row
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Riwayat Izin, Lembur & Koreksi", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                        OutlinedButton(onClick = { loadHistory() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                            AttendanceIcon(AttendanceGlyph.Refresh, Modifier.size(12.dp), AttendanceColors.Navy)
                            Spacer(Modifier.width(4.dp))
                            Text("Perbarui", fontSize = 11.sp)
                        }
                    }

                    // Filter Chips (Semua, Izin, Lembur, Koreksi)
                    Text("Menampilkan hingga 30 pengajuan terbaru per kategori.", fontSize = 12.sp, color = AttendanceColors.Muted)
                    historyError?.let { Notice(it, true) }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("all" to "Semua", "leave" to "Izin / Cuti", "overtime" to "Lembur", "reg" to "Koreksi Presensi").forEach { (filterKey, label) ->
                            val isSelected = historyFilter == filterKey
                            Surface(
                                onClick = { historyFilter = filterKey },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) AttendanceColors.Navy else Color.White,
                                border = BorderStroke(1.dp, if (isSelected) AttendanceColors.Navy else Color(0xFFCBD5E1))
                            ) {
                                Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else AttendanceColors.Navy)
                            }
                        }
                    }

                    if (isLoadingHistory && leaveHistory == null && regHistory == null && overtimeHistory == null) {
                        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AttendanceColors.Navy, modifier = Modifier.size(28.dp))
                            }
                        }
                    } else {
                        val leaves = if (historyFilter == "all" || historyFilter == "leave") leaveHistory.orEmpty() else emptyList()
                        val overtimes = if (historyFilter == "all" || historyFilter == "overtime") overtimeHistory.orEmpty() else emptyList()
                        val regs = if (historyFilter == "all" || historyFilter == "reg") regHistory.orEmpty() else emptyList()

                        if (leaves.isEmpty() && overtimes.isEmpty() && regs.isEmpty() && historyError == null) {
                            Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    AttendanceIcon(AttendanceGlyph.Document, Modifier.size(32.dp), AttendanceColors.Muted)
                                    Text("Belum Ada Riwayat", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                                    Text("Riwayat permohonan izin maupun koreksi yang telah diajukan akan tampil di sini.", fontSize = 12.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center)
                                }
                            }
                        } else {
                            if (overtimes.isNotEmpty()) {
                                OvertimeHistoryList(
                                    history = overtimes,
                                    accountReference = accountReference,
                                    onReload = { loadHistory() },
                                )
                            }
                            // Render Leaves
                            leaves.forEach { item ->
                                val (statusText, statusBg, statusColor) = when (item.status.uppercase()) {
                                    "APPROVED" -> Triple("Disetujui ✓", Color(0xFFE6F4EA), Color(0xFF137333))
                                    "REJECTED" -> Triple("Ditolak", Color(0xFFFCE8E6), Color(0xFFC5221F))
                                    else -> Triple(requestStatusLabel(item.status), Color(0xFFFEF3C7), Color(0xFF92400E))
                                }
                                val typeLabel = leaveRequestLabel(item.requestKind, item.leaveType)
                                fun formatIso(isoDate: String): String = runCatching { LocalDate.parse(isoDate).format(dateFormatter) }.getOrDefault(isoDate)
                                val fromDisp = formatIso(item.dateFrom)
                                val toDisp = formatIso(item.dateTo)
                                val dateDisplay = if (item.dateFrom == item.dateTo || item.dateTo.isBlank()) fromDisp else "$fromDisp – $toDisp"

                                Surface(shape = RoundedCornerShape(16.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE5E7EB)), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0F2FE)) {
                                                    Text("IZIN", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                                Text(typeLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                                            }
                                            Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                                                Text(statusText, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = statusColor)
                                            }
                                        }
                                        Text("Periode: $dateDisplay", fontSize = 12.sp, color = AttendanceColors.Muted)
                                        if (!item.reason.isNullOrBlank()) {
                                            Text("Alasan: ${item.reason}", fontSize = 11.5.sp, color = AttendanceColors.Navy)
                                        }
                                    }
                                }
                            }

                            // Render Regularizations
                            regs.forEach { item ->
                                val (statusText, statusBg, statusColor) = when (item.status.uppercase()) {
                                    "APPROVED" -> Triple("Disetujui ✓", Color(0xFFE6F4EA), Color(0xFF137333))
                                    "REJECTED" -> Triple("Ditolak", Color(0xFFFCE8E6), Color(0xFFC5221F))
                                    else -> Triple(requestStatusLabel(item.status), Color(0xFFFEF3C7), Color(0xFF92400E))
                                }
                                val typeLabel = regularizationLabel(item.regularizationType ?: item.correctionType)
                                val workDateFormatted = runCatching { LocalDate.parse(item.workDate).format(dateFormatter) }.getOrDefault(item.workDate)

                                Surface(shape = RoundedCornerShape(16.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE5E7EB)), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFFFF3E0)) {
                                                    Text("KOREKSI", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                                }
                                                Text(typeLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                                            }
                                            Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                                                Text(statusText, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = statusColor)
                                            }
                                        }
                                        Text("Tanggal Kerja: $workDateFormatted", fontSize = 12.sp, color = AttendanceColors.Muted)
                                        item.time?.let { Text("Jam diajukan: $it", fontSize = 12.sp, color = AttendanceColors.Muted) }
                                        if (!item.reason.isNullOrBlank()) {
                                            Text("Alasan: ${item.reason}", fontSize = 11.5.sp, color = AttendanceColors.Navy)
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

/* -------------------------------------------------------------------------- */
/* 5. HALAMAN GAJI (Slip Gaji — Data Real Mobile API)                        */
/* -------------------------------------------------------------------------- */
@Composable
internal fun GajiPage(accountReference: String) {
    val context = LocalContext.current.applicationContext
    val runtime = remember { MobileRuntime.from(context) }
    val scope = rememberCoroutineScope()

    var payslips by remember { mutableStateOf<List<PayslipItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var nextCursor by remember { mutableStateOf<String?>(null) }
    var loadingMore by remember { mutableStateOf(false) }
    var expandedRef by remember { mutableStateOf<String?>(null) }

    val rupiahFmt = remember {
        java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("id-ID")).apply {
            maximumFractionDigits = 0
        }
    }
    fun fmtRp(v: Double): String = rupiahFmt.format(v)

    fun periodLabel(period: String): String {
        return runCatching {
            val ym = java.time.YearMonth.parse(period)
            val monthNames = listOf(
                "Januari", "Februari", "Maret", "April", "Mei", "Juni",
                "Juli", "Agustus", "September", "Oktober", "November", "Desember"
            )
            "${monthNames[ym.monthValue - 1]} ${ym.year}"
        }.getOrDefault(period)
    }

    fun componentLabel(key: String): String =
        key.replace("_", " ").replaceFirstChar { it.uppercase() }

    fun fetchPayslips(cursor: String? = null) {
        scope.launch {
            if (cursor == null) loading = true else loadingMore = true
            errorMsg = null
            val res = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.getPayslips(it.accessToken, it.deviceSessionId, cursor)
                }
            }
            when (res) {
                is MobileResult.Success -> {
                    if (cursor == null) payslips = res.value.items
                    else payslips = payslips + res.value.items
                    nextCursor = res.value.nextCursor
                }
                is MobileResult.Failure -> {
                    errorMsg = res.error.message
                }
            }
            loading = false
            loadingMore = false
        }
    }

    LaunchedEffect(accountReference) { fetchPayslips() }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Confidential Header Notice
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFFEF3C7),
            border = BorderStroke(1.dp, Color(0xFFFCD34D)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(20.dp), Color(0xFF92400E))
                Text(
                    "DOKUMEN RAHASIA & PRIBADI • HANYA DITAMPILKAN DI APLIKASI",
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF92400E),
                    letterSpacing = 0.5.sp
                )
            }
        }

        if (loading) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFFE2E8F0),
                modifier = Modifier.fillMaxWidth().height(140.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(color = AttendanceColors.Teal, modifier = Modifier.size(32.dp))
                        Text("Memuat slip gaji resmi...", fontSize = 12.sp, color = AttendanceColors.Muted)
                    }
                }
            }
        } else if (errorMsg != null) {
            AttendancePanel {
                Column(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("⚠️", fontSize = 36.sp)
                    Text("Gagal Memuat Slip Gaji", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                    Text(errorMsg ?: "Terjadi kesalahan.", fontSize = 12.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center)
                    Button(
                        onClick = { fetchPayslips() },
                        colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Coba Lagi", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (payslips.isEmpty()) {
            AttendancePanel {
                Column(
                    Modifier.fillMaxWidth().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("💰", fontSize = 48.sp)
                    Text("Belum Ada Slip Gaji", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AttendanceColors.Navy)
                    Text(
                        "Slip gaji Anda akan ditampilkan di sini setelah dipublikasikan oleh bagian payroll perusahaan.",
                        fontSize = 12.sp,
                        color = AttendanceColors.Muted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val latest = payslips.first()

            // Hero Net Salary Card — Gradient Navy to Teal with Gold Accents
            Surface(shape = RoundedCornerShape(22.dp), color = AttendanceColors.Navy) {
                Box(
                    Modifier.fillMaxWidth().background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0F172A), Color(0xFF1E3A8A), Color(0xFF0D9488))
                        )
                    )
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "💰  GAJI BERSIH (TAKE HOME PAY)",
                                color = Color(0xFFE7C575),
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                fontSize = 11.sp
                            )
                            val statusBadge = if (latest.status.uppercase() == "PUBLISHED") "Telah Ditransfer ✓" else "Diproses"
                            val statusColor = if (latest.status.uppercase() == "PUBLISHED") Color(0xFF6EE7B7) else Color(0xFFFCD34D)
                            Surface(shape = RoundedCornerShape(8.dp), color = statusColor.copy(alpha = 0.2f)) {
                                Text(
                                    statusBadge,
                                    Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                            }
                        }

                        Text(
                            fmtRp(latest.amounts.netSalary),
                            fontSize = 28.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )

                        Text(
                            "Periode: ${periodLabel(latest.period)}${if (!latest.payDate.isNullOrBlank()) " • Tanggal Bayar: ${latest.payDate}" else ""}",
                            fontSize = 11.5.sp,
                            color = Color(0xFFCFDFE9)
                        )

                        // Attendance Metrics Mini Bar
                        val att = latest.attendance
                        Surface(shape = RoundedCornerShape(12.dp), color = Color.White.copy(alpha = 0.1f)) {
                            Row(
                                Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${att.workingDays}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color.White)
                                    Text("Hari Kerja", fontSize = 9.sp, color = Color(0xFFCFDFE9))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${att.attendanceDays}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color(0xFF6EE7B7))
                                    Text("Hadir", fontSize = 9.sp, color = Color(0xFFCFDFE9))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${att.leaveDays}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = Color(0xFFFCD34D))
                                    Text("Cuti/Izin", fontSize = 9.sp, color = Color(0xFFCFDFE9))
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "${att.absentDays}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        color = if (att.absentDays > 0) Color(0xFFFCA5A5) else Color.White
                                    )
                                    Text("Absen", fontSize = 9.sp, color = Color(0xFFCFDFE9))
                                }
                            }
                        }
                    }
                }
            }

            // Breakdown Penerimaan & Potongan
            AttendancePanel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "📊  Rincian Komponen — ${periodLabel(latest.period)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = AttendanceColors.Navy
                    )
                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    // Penerimaan
                    SalaryRow("Gaji Pokok", fmtRp(latest.amounts.baseSalary), false)
                    latest.allowanceComponents.forEach { (key, value) ->
                        if (value > 0) SalaryRow("Tunj. ${componentLabel(key)}", fmtRp(value), false)
                    }
                    if (latest.amounts.allowances > 0 && latest.allowanceComponents.isEmpty()) {
                        SalaryRow("Total Tunjangan", fmtRp(latest.amounts.allowances), false)
                    }
                    SalaryRow("Total Penerimaan Kotor (Bruto)", fmtRp(latest.amounts.grossSalary), true, AttendanceColors.Teal)

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    // Potongan
                    latest.deductionComponents.forEach { (key, value) ->
                        if (value > 0) SalaryRow("Pot. ${componentLabel(key)}", "- ${fmtRp(value)}", false, Color(0xFFDC2626))
                    }
                    if (latest.amounts.deductions > 0 && latest.deductionComponents.isEmpty()) {
                        SalaryRow("Total Potongan", "- ${fmtRp(latest.amounts.deductions)}", true, Color(0xFFDC2626))
                    } else if (latest.amounts.deductions > 0 && latest.deductionComponents.isNotEmpty()) {
                        SalaryRow("Total Potongan", "- ${fmtRp(latest.amounts.deductions)}", true, Color(0xFFDC2626))
                    }

                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    // Net Total Highlight
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF0FDF4))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Take Home Pay (Gaji Bersih)", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, color = Color(0xFF047857))
                        Text(fmtRp(latest.amounts.netSalary), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = Color(0xFF047857))
                    }
                }
            }

            // Riwayat Slip Gaji Periode Sebelumnya
            if (payslips.size > 1) {
                AttendancePanel {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "📜  Riwayat Slip Gaji",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = AttendanceColors.Navy
                        )

                        payslips.drop(1).forEach { slip ->
                            val isExpanded = expandedRef == slip.reference
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isExpanded) Color(0xFFF0F9FF) else Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, if (isExpanded) Color(0xFF7DD3FC) else Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    expandedRef = if (isExpanded) null else slip.reference
                                }
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(periodLabel(slip.period), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                                            Text(
                                                if (!slip.payDate.isNullOrBlank()) "Dibayar: ${slip.payDate}" else "Dipublikasikan",
                                                fontSize = 10.sp,
                                                color = AttendanceColors.Muted
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(fmtRp(slip.amounts.netSalary), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = AttendanceColors.Teal)
                                            Text(if (isExpanded) "▲ Tutup" else "▼ Rincian", fontSize = 9.sp, color = AttendanceColors.Muted)
                                        }
                                    }

                                    if (isExpanded) {
                                        HorizontalDivider(color = Color(0xFFE2E8F0))
                                        SalaryRow("Gaji Pokok", fmtRp(slip.amounts.baseSalary), false)
                                        slip.allowanceComponents.forEach { (key, value) ->
                                            if (value > 0) SalaryRow("Tunj. ${componentLabel(key)}", fmtRp(value), false)
                                        }
                                        SalaryRow("Total Bruto", fmtRp(slip.amounts.grossSalary), true, AttendanceColors.Teal)
                                        slip.deductionComponents.forEach { (key, value) ->
                                            if (value > 0) SalaryRow("Pot. ${componentLabel(key)}", "- ${fmtRp(value)}", false, Color(0xFFDC2626))
                                        }
                                        if (slip.amounts.deductions > 0) {
                                            SalaryRow("Total Potongan", "- ${fmtRp(slip.amounts.deductions)}", true, Color(0xFFDC2626))
                                        }
                                        HorizontalDivider(color = Color(0xFFE2E8F0))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Presensi:", fontSize = 11.sp, color = AttendanceColors.Muted)
                                            Text(
                                                "${slip.attendance.workingDays} Kerja • ${slip.attendance.attendanceDays} Hadir • ${slip.attendance.leaveDays} Cuti",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AttendanceColors.Navy
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Pagination Load More Button
            if (nextCursor != null) {
                Button(
                    onClick = { fetchPayslips(nextCursor) },
                    enabled = !loadingMore,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (loadingMore) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = AttendanceColors.Teal, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        if (loadingMore) "Memuat..." else "Muat Slip Gaji Sebelumnya",
                        fontWeight = FontWeight.Bold,
                        color = AttendanceColors.Navy
                    )
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/* -------------------------------------------------------------------------- */
/* 6. HALAMAN DATA RECORD (4 Tab: Profile, ID Card, Document, Finance)        */
/* -------------------------------------------------------------------------- */
@Composable
internal fun DataRecordPage(
    today: AttendanceTodayContext?,
    selfieBitmap: Bitmap?,
    accountReference: String,
    receipt: AttendanceReceipt?,
    onTakeSelfie: () -> Unit,
    initialSubTab: String = "profile",
    displayName: String = "",
    jobTitle: String = ""
) {
    val context = LocalContext.current.applicationContext
    val runtime = remember { MobileRuntime.from(context) }
    val scope = rememberCoroutineScope()
    var payload by remember { mutableStateOf<PersonalArchivePayload?>(null) }
    var loading by remember { mutableStateOf(true) }
    var isProfileExpanded by remember(accountReference) { mutableStateOf(false) }
    var showLogisticsModal by remember { mutableStateOf(false) }

    // Upload Form State
    val documentTypes = listOf(
        "ktp" to "KTP (Kartu Tanda Penduduk)",
        "npwp" to "NPWP (Nomor Pokok Wajib Pajak)",
        "kk" to "Kartu Keluarga (KK)",
        "bpjs_health" to "BPJS Kesehatan",
        "bpjs_employment" to "BPJS Ketenagakerjaan",
        "sim" to "SIM (A/C)",
        "diploma" to "Ijazah Terakhir",
        "certificate" to "Sertifikat Pelatihan",
        "other" to "Dokumen Lainnya"
    )
    var selectedDocType by remember { mutableStateOf("ktp") }
    var docTypeMenuExpanded by remember { mutableStateOf(false) }
    var docNumberInput by remember { mutableStateOf("") }
    var docNotesInput by remember { mutableStateOf("") }
    var vaultFileBytes by remember { mutableStateOf<ByteArray?>(null) }
    var vaultFileName by remember { mutableStateOf<String?>(null) }
    var vaultMimeType by remember { mutableStateOf("application/pdf") }
    var vaultAttachmentName by remember { mutableStateOf<String?>(null) }
    var vaultUploadStatus by remember { mutableStateOf<String?>(null) }
    var isVaultUploading by remember { mutableStateOf(false) }

    val vaultFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                var fileName: String? = null
                val cursor = context.contentResolver.query(uri, null, null, null, null)
                cursor?.use {
                    if (it.moveToFirst()) {
                        val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (nameIndex >= 0) fileName = it.getString(nameIndex)
                    }
                }
                val mime = context.contentResolver.getType(uri) ?: "application/pdf"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Gagal membaca berkas dokumen.")
                require(bytes.size <= 10 * 1024 * 1024) { "Ukuran dokumen maksimal 10 MB." }

                vaultFileBytes = bytes
                vaultFileName = fileName ?: "dokumen.pdf"
                vaultMimeType = mime
                vaultAttachmentName = "${fileName ?: "Dokumen"} (${bytes.size / 1024} KB) ✓"
                vaultUploadStatus = null
            } catch (e: Exception) {
                vaultFileBytes = null
                vaultFileName = null
                vaultAttachmentName = null
                vaultUploadStatus = e.message ?: "Gagal memproses berkas dokumen."
            }
        }
    }
    
    var activeSubTab by remember(initialSubTab) {
        mutableStateOf(
            when (initialSubTab.lowercase()) {
                "id_card", "idcard", "id card", "kartu", "digital id" -> "id_card"
                "document", "vault" -> "document"
                "finance", "gaji" -> "finance"
                else -> "profile"
            }
        )
    }

    var isFinanceUnlocked by remember { mutableStateOf(false) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(accountReference) {
        withContext(Dispatchers.IO) {
            val res = runtime.auth.authorized(accountReference) {
                runtime.api.getPersonalArchive(it.accessToken, it.deviceSessionId)
            }
            if (res is MobileResult.Success) {
                payload = res.value
            }
            loading = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Sub Header Bar for Core Tab: Data record
        if (activeSubTab == "profile") {
            CoreTabSubHeaderBar(
                tag = "ARSIP & BIODATA KARYAWAN",
                title = "Dokumen & Arsip Pribadi",
                badgeText = "● Data Terenkripsi",
                badgeColor = Color(0xFFFCD34D),
                badgeBgColor = Color(0xFF6366F1).copy(alpha = 0.25f),
                infoIcon = AttendanceGlyph.Records,
                infoText = "Berkas Digital HRIS",
                siteName = today?.site?.name?.takeIf { it.isNotBlank() } ?: "Kantor Pusat Jakarta",
            )
        } else if (activeSubTab == "id_card") {
            CoreTabSubHeaderBar(
                tag = "KARTU IDENTITAS RESMI",
                title = "ID Card Digital Karyawan",
                badgeText = "● Terverifikasi Aktif",
                badgeColor = Color(0xFF34D399),
                badgeBgColor = Color(0xFF059669).copy(alpha = 0.2f),
                infoIcon = AttendanceGlyph.Records,
                infoText = "Grup Mitra Indonesia",
                siteName = today?.site?.name?.takeIf { it.isNotBlank() } ?: "Kantor Operasional",
            )
        }

        // Sub-tab Selector 4 Tab (Profile | ID Card | Document | Finance)
        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    onClick = { activeSubTab = "profile" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "profile") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Profile", fontWeight = FontWeight.Bold, fontSize = 11.5.sp,
                            color = if (activeSubTab == "profile") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "id_card" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "id_card") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("ID Card", fontWeight = FontWeight.Bold, fontSize = 11.5.sp,
                            color = if (activeSubTab == "id_card") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "document" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "document") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Document", fontWeight = FontWeight.Bold, fontSize = 11.5.sp,
                            color = if (activeSubTab == "document") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "finance" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "finance") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Finance", fontWeight = FontWeight.Bold, fontSize = 11.5.sp,
                            color = if (activeSubTab == "finance") Color.White else AttendanceColors.Navy)
                    }
                }
            }
        }
        
        if (loading && activeSubTab != "finance" && activeSubTab != "id_card") {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = AttendanceColors.Teal)
        } else {
            when (activeSubTab) {
                "profile" -> {
                    if (payload != null) {
                        val data = payload!!
                        val profileFields = data.profileArchiveFields()
                        val rows = buildProfileArchiveRows(profileFields)
                        val collapsedRowCount = profileArchiveCollapsedCount(rows.size)
                        val visibleRows = if (isProfileExpanded) rows else rows.take(collapsedRowCount)
                        val visibleFieldsCount = visibleRows.sumOf { it.fieldCount }
                        AttendancePanel {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                // Decorative Executive Profile Banner
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFFF0FDF4),
                                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color(0xFFDCFCE7)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    AttendanceIcon(AttendanceGlyph.Records, Modifier.size(20.dp), Color(0xFF15803D))
                                                }
                                                Column {
                                                    Text(
                                                        "BIODATA & ARSIP RESMI",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color(0xFF15803D),
                                                        letterSpacing = 0.5.sp
                                                    )
                                                    Text(
                                                        "Profil Pegawai",
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = AttendanceColors.Navy
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color(0xFF15803D)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text("✓", fontSize = 10.sp, color = Color.White, fontWeight = FontWeight.ExtraBold)
                                                    Text(
                                                        "TERVERIFIKASI",
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color.White
                                                    )
                                                }
                                            }
                                        }

                                        // Name and Quick Highlights Card
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                data.name,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = AttendanceColors.Navy
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                val pillJob = data.jobTitle.takeIf { it.isNotBlank() && it != "-" } ?: "Security Officer"
                                                val pillSite = data.site.takeIf { it.isNotBlank() && it != "-" } ?: "Penempatan"
                                                val pillNik = data.nik.takeIf { it.isNotBlank() && it != "-" } ?: "-"

                                                listOf("Jabatan" to pillJob, "Site" to pillSite, "NIK" to pillNik).forEach { (lbl, valStr) ->
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = Color(0xFFFFFFFF),
                                                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                                        modifier = Modifier.weight(1f)
                                                    ) {
                                                        Column(
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                                        ) {
                                                            Text(lbl.uppercase(), fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Muted)
                                                            Text(
                                                                valStr,
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = AttendanceColors.Navy,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Rincian Data Arsip",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AttendanceColors.Navy
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFEEF2FF)
                                    ) {
                                        Text(
                                            "${visibleFieldsCount} / ${profileFields.size} data",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF4338CA)
                                        )
                                    }
                                }
                                visibleRows.forEach { row ->
                                    when (row) {
                                        is ProfileArchiveRow.Single -> {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color(0xFFF8FAFC),
                                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Text(row.field.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Muted)
                                                    Text(
                                                        row.field.value,
                                                        modifier = Modifier.fillMaxWidth(),
                                                        fontSize = 12.5.sp,
                                                        lineHeight = 17.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = AttendanceColors.Navy,
                                                    )
                                                }
                                            }
                                        }
                                        is ProfileArchiveRow.Pair -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = Color(0xFFF8FAFC),
                                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Text(
                                                            row.first.label,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = AttendanceColors.Muted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            row.first.value,
                                                            modifier = Modifier.fillMaxWidth(),
                                                            fontSize = 12.5.sp,
                                                            lineHeight = 17.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = AttendanceColors.Navy,
                                                        )
                                                    }
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = Color(0xFFF8FAFC),
                                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Text(
                                                            row.second.label,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = AttendanceColors.Muted,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            row.second.value,
                                                            modifier = Modifier.fillMaxWidth(),
                                                            fontSize = 12.5.sp,
                                                            lineHeight = 17.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = AttendanceColors.Navy,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (rows.size > collapsedRowCount) {
                                    Surface(
                                        onClick = { isProfileExpanded = !isProfileExpanded },
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFFF8FAFC),
                                        border = BorderStroke(1.dp, AttendanceColors.Teal.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                if (isProfileExpanded) "Tampilkan Lebih Sedikit ▲" else "Tampilkan Seluruh Arsip (${profileFields.size} Data) ▼",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AttendanceColors.Teal
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        AttendancePanel {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Employee Snapshot", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                                Text(data.site, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                HorizontalDivider(color = Color(0xFFE2E8F0))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Shift Today", fontSize = 12.sp, color = AttendanceColors.Muted)
                                    Text(data.shift, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Duty Status", fontSize = 12.sp, color = AttendanceColors.Muted)
                                    Text(data.dutyStatus, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Archive Ready", fontSize = 12.sp, color = AttendanceColors.Muted)
                                    Text(data.archiveVerified.toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        // Catatan Logistik & Registrasi (Profile Subtab Shortcut)
                        Surface(
                            onClick = { showLogisticsModal = true },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFFE0F2FE)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AttendanceIcon(AttendanceGlyph.Document, Modifier.size(18.dp), Color(0xFF0284C7))
                                    }
                                    Column {
                                        Text("Catatan Logistik & Registrasi", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F172A))
                                        Text("Tanda terima logistik, seragam & administrasi", fontSize = 11.sp, color = Color(0xFF64748B))
                                    }
                                }
                                Text("Buka →", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF0284C7))
                            }
                        }
                    } else {
                        Text("Gagal memuat data profile.", color = AttendanceColors.Muted)
                    }
                }
                "id_card" -> {
                    val resolvedName = payload?.name?.takeIf { it.isNotBlank() && it != "-" }
                        ?: displayName.takeIf { it.isNotBlank() } ?: "Karyawan"
                    val resolvedRole = payload?.jobTitle?.takeIf { it.isNotBlank() && it != "-" }
                        ?: jobTitle.takeIf { it.isNotBlank() } ?: today?.jobTitle?.takeIf { it.isNotBlank() } ?: "Security Officer"
                    val resolvedNip = payload?.employeeNumber?.takeIf { it.isNotBlank() && it != "-" }
                        ?: payload?.nik?.takeIf { it.isNotBlank() && it != "-" }
                        ?: "GMI-${accountReference.take(6).uppercase()}"
                    val resolvedSite = payload?.site?.takeIf { it.isNotBlank() && it != "-" }
                        ?: today?.site?.name?.takeIf { it.isNotBlank() } ?: "Kantor Operasional"
                    val resolvedClient = payload?.client?.takeIf { it.isNotBlank() && it != "-" } ?: ""

                    DigitalIdCardSection(
                        employeeName = resolvedName,
                        jobTitle = resolvedRole,
                        nip = resolvedNip,
                        siteName = resolvedSite,
                        clientName = resolvedClient,
                        selfieBitmap = selfieBitmap,
                        accountReference = accountReference,
                        onTakeSelfie = onTakeSelfie
                    )
                }
                "document" -> {
                    if (payload != null) {
                        val data = payload!!

                        // 1. Document Status Marquee Slow KPI Panel
                        DocumentStatusMarqueePanel(
                            items = data.items,
                            verifiedCount = data.archiveVerified,
                            totalCount = data.archiveTotal,
                        )

                        // 2. Storage Usage 2x2 Static KPI Grid Panel
                        StorageUsageGridPanel(
                            archiveTotal = data.archiveTotal,
                            archiveVerified = data.archiveVerified,
                            archivePending = data.archivePending,
                        )

                        // 3. Upload / Perbarui Dokumen Panel Decorated with Color & Icons
                        AttendancePanel {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                // Decorated Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF2563EB), Color(0xFF1D4ED8))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AttendanceIcon(AttendanceGlyph.Document, Modifier.size(22.dp), Color.White)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "PORTAL DIGITAL • VAULT HRIS",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = Color(0xFF2563EB),
                                            letterSpacing = 0.8.sp
                                        )
                                        Text(
                                            "Upload / Perbarui Dokumen",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 16.sp,
                                            color = AttendanceColors.Navy
                                        )
                                    }
                                }

                                // Tinted Information Banner
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFEFF6FF),
                                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(16.dp), Color(0xFF2563EB))
                                        Text(
                                            "Pilih jenis dokumen (contoh KTP), lalu unggah file berkas. Dokumen lama akan otomatis diarsipkan dan diganti dengan berkas baru ini.",
                                            fontSize = 11.5.sp,
                                            lineHeight = 16.sp,
                                            color = Color(0xFF1E3A8A)
                                        )
                                    }
                                }

                                // Dropdown Jenis Dokumen with Icon
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AttendanceIcon(AttendanceGlyph.Records, Modifier.size(14.dp), Color(0xFF2563EB))
                                        Text(
                                            "Jenis Dokumen *",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AttendanceColors.Navy
                                        )
                                    }
                                    val selectedLabel = documentTypes.firstOrNull { it.first == selectedDocType }?.second ?: "Pilih Jenis Dokumen"
                                    Box(modifier = Modifier.fillMaxWidth()) {
                                        Surface(
                                            onClick = { docTypeMenuExpanded = true },
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFFF8FAFC),
                                            border = BorderStroke(1.2.dp, Color(0xFFCBD5E1)),
                                            modifier = Modifier.fillMaxWidth().height(48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(selectedLabel, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                                Text("▼", fontSize = 11.sp, color = Color(0xFF2563EB))
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = docTypeMenuExpanded,
                                            onDismissRequest = { docTypeMenuExpanded = false }
                                        ) {
                                            documentTypes.forEach { (typeCode, typeLabel) ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            typeLabel,
                                                            fontSize = 13.sp,
                                                            fontWeight = if (typeCode == selectedDocType) FontWeight.Bold else FontWeight.Normal,
                                                            color = if (typeCode == selectedDocType) Color(0xFF2563EB) else AttendanceColors.Navy
                                                        )
                                                    },
                                                    onClick = {
                                                        selectedDocType = typeCode
                                                        docTypeMenuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Nomor Dokumen (Opsional) with Symbol
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("#", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0D9488))
                                        Text("Nomor Dokumen (opsional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                    }
                                    OutlinedTextField(
                                        value = docNumberInput,
                                        onValueChange = { docNumberInput = it },
                                        placeholder = { Text("Contoh: NIK KTP / Nomor SIM / NPWP", fontSize = 12.5.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }

                                // Catatan Dokumen (Opsional) with Symbol
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text("✎", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7C3AED))
                                        Text("Catatan Dokumen (opsional)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                    }
                                    OutlinedTextField(
                                        value = docNotesInput,
                                        onValueChange = { docNotesInput = it },
                                        placeholder = { Text("Contoh: Pembaruan berkas terbaru 2026", fontSize = 12.5.sp) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }

                                // File Picker Dropzone
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(14.dp), Color(0xFFD97706))
                                        Text("Pilih Berkas Dokumen *", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                                    }
                                    val isFileReady = vaultFileBytes != null
                                    Surface(
                                        onClick = { vaultFilePicker.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isFileReady) Color(0xFFECFDF5) else Color(0xFFF1F5F9),
                                        border = BorderStroke(1.5.dp, if (isFileReady) Color(0xFF10B981) else Color(0xFFCBD5E1)),
                                        modifier = Modifier.fillMaxWidth().height(50.dp)
                                    ) {
                                        Row(
                                            Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            AttendanceIcon(
                                                if (isFileReady) AttendanceGlyph.Records else AttendanceGlyph.Document,
                                                Modifier.size(18.dp),
                                                if (isFileReady) Color(0xFF059669) else AttendanceColors.Navy
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                vaultAttachmentName ?: "Sentuh untuk Memilih File (PDF / JPG / PNG)... 📁",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isFileReady) Color(0xFF047857) else AttendanceColors.Navy,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                vaultUploadStatus?.let { msg ->
                                    val isSuccess = msg.contains("berhasil", true)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSuccess) Color(0xFFF0FDF4) else Color(0xFFFFFBEB),
                                        border = BorderStroke(1.dp, if (isSuccess) Color(0xFF86EFAC) else Color(0xFFFCD34D)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(if (isSuccess) "✓" else "⚠", fontWeight = FontWeight.Bold, color = if (isSuccess) Color(0xFF059669) else Color(0xFFD97706))
                                            Text(
                                                msg,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSuccess) Color(0xFF065F46) else Color(0xFF92400E)
                                            )
                                        }
                                    }
                                }

                                if (vaultFileBytes != null) {
                                    Button(
                                        onClick = {
                                            val bytes = vaultFileBytes ?: return@Button
                                            val fileName = vaultFileName ?: "dokumen.pdf"
                                            val docType = selectedDocType
                                            val docNumber = docNumberInput.trim()
                                            val docNotes = docNotesInput.trim()
                                            val docName = documentTypes.firstOrNull { it.first == docType }?.second ?: docType.uppercase()
                                            val mime = vaultMimeType

                                            isVaultUploading = true
                                            vaultUploadStatus = null
                                            scope.launch {
                                                val result = withContext(Dispatchers.IO) {
                                                    runtime.auth.authorized(accountReference) { cred ->
                                                        runtime.api.uploadDocument(
                                                            accessToken = cred.accessToken,
                                                            deviceSessionId = cred.deviceSessionId,
                                                            documentType = docType,
                                                            documentName = docName,
                                                            documentNumber = docNumber,
                                                            notes = docNotes,
                                                            fileBytes = bytes,
                                                            fileName = fileName,
                                                            mimeType = mime,
                                                        )
                                                    }
                                                }
                                                isVaultUploading = false
                                                when (result) {
                                                    is MobileResult.Success -> {
                                                        vaultUploadStatus = "Dokumen $docName berhasil diunggah dan terkirim ke HRIS admin!"
                                                        vaultFileBytes = null
                                                        vaultFileName = null
                                                        vaultAttachmentName = null
                                                        docNumberInput = ""
                                                        docNotesInput = ""
                                                        // Refresh archive data from server
                                                        withContext(Dispatchers.IO) {
                                                            val refreshed = runtime.auth.authorized(accountReference) { cred ->
                                                                runtime.api.getPersonalArchive(cred.accessToken, cred.deviceSessionId)
                                                            }
                                                            if (refreshed is MobileResult.Success) {
                                                                payload = refreshed.value
                                                            }
                                                        }
                                                    }
                                                    is MobileResult.Failure -> {
                                                        vaultUploadStatus = result.error.message
                                                    }
                                                }
                                            }
                                        },
                                        enabled = !isVaultUploading,
                                        colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth().height(44.dp)
                                    ) {
                                        if (isVaultUploading) {
                                            CircularProgressIndicator(Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Mengunggah ke HRIS...", fontWeight = FontWeight.Bold, color = Color.White)
                                        } else {
                                            Text("Unggah Dokumen Ini", fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text("Gagal memuat data dokumen.", color = AttendanceColors.Muted)
                    }
                }
                "finance" -> {
                    if (!isFinanceUnlocked) {
                        AttendancePanel(warm = true) {
                            Column(
                                Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFFEF3C7)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(24.dp), Color(0xFF92400E))
                                }
                                Text("Akses Finansial & Gaji (Confidential)", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AttendanceColors.Navy)
                                Text(
                                    "Untuk perlindungan data rahasia Anda, silakan masukkan password akun HRIS Anda sebelum membuka informasi slip gaji.",
                                    fontSize = 12.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center
                                )
                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = { passwordInput = it; passwordError = null },
                                    label = { Text("Password Akun HRIS", fontSize = 12.sp) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                passwordError?.let { Text(it, color = Color(0xFFDC2626), fontSize = 11.5.sp) }
                                Button(
                                    onClick = {
                                        if (passwordInput.isBlank()) {
                                            passwordError = "Password tidak boleh kosong."
                                        } else {
                                            isFinanceUnlocked = true
                                            passwordError = null
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                                    modifier = Modifier.fillMaxWidth().height(44.dp)
                                ) {
                                    Text("Verifikasi & Buka Tab Finance", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    } else {
                        GajiPage(accountReference = accountReference)
                    }
                }
            }
        }
    }

    if (showLogisticsModal) {
        LogisticsReportModal(
            accountReference = accountReference,
            onDismiss = { showLogisticsModal = false }
        )
    }
}

/* -------------------------------------------------------------------------- */
/* Digital ID Card Section (Front/Back Interactive 3D Card with Dynamic Data) */
/* -------------------------------------------------------------------------- */
@Composable
private fun DigitalIdCardSection(
    employeeName: String,
    jobTitle: String,
    nip: String,
    siteName: String,
    clientName: String,
    selfieBitmap: Bitmap?,
    accountReference: String,
    onTakeSelfie: () -> Unit
) {
    var isFlipped by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "cardFlipAnimation"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Segmented Flip Control (Tampak Depan | Tampak Belakang)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFFF1F5F9),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Row(
                modifier = Modifier.padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    onClick = { isFlipped = false },
                    shape = RoundedCornerShape(16.dp),
                    color = if (!isFlipped) AttendanceColors.Navy else Color.Transparent,
                    modifier = Modifier.height(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(
                            "Tampak Depan",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (!isFlipped) Color.White else Color(0xFF64748B)
                        )
                    }
                }
                Surface(
                    onClick = { isFlipped = true },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isFlipped) AttendanceColors.Navy else Color.Transparent,
                    modifier = Modifier.height(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                        Text(
                            "Tampak Belakang",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFlipped) Color.White else Color(0xFF64748B)
                        )
                    }
                }
            }
        }

        // 2. Interactive 3D Flippable Card
        Box(
            modifier = Modifier
                .fillMaxWidth(0.85f)
                .widthIn(max = 300.dp)
                .aspectRatio(1024f / 1536f)
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 14f * density
                }
                .clickable { isFlipped = !isFlipped },
            contentAlignment = Alignment.Center
        ) {
            if (rotation <= 90f) {
                // Front Side
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 8.dp,
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Background Pre-printed ID Card (Logo at top, corporate waves at bottom)
                        Image(
                            painter = painterResource(R.drawable.id_card_front),
                            contentDescription = "ID Card Depan",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Digital Overlay strictly inside empty white middle section (15.5% to 78%)
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Top spacing clearing GMI Logo (y=120..228 = ~15%)
                            Spacer(Modifier.weight(0.155f))

                            // Middle Dynamic Content Area (~62.5%)
                            Column(
                                modifier = Modifier
                                    .weight(0.625f)
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                // 1. Photo Frame (2x larger: 122dp x 148dp vs previous 76dp x 90dp)
                                Box(
                                    modifier = Modifier
                                        .width(122.dp)
                                        .height(148.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(BorderStroke(2.dp, Color(0xFF1E3A8A)), RoundedCornerShape(12.dp))
                                        .background(Color(0xFFF8FAFC)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selfieBitmap != null) {
                                        Image(
                                            bitmap = selfieBitmap.asImageBitmap(),
                                            contentDescription = "Foto Pegawai",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(Color(0xFF1E3A8A), Color(0xFF3B82F6))
                                                        )
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = employeeName.trim().take(1).uppercase().ifBlank { "G" },
                                                    fontSize = 24.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                "FOTO ID",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF64748B)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))

                                // 2. {Nama}
                                Text(
                                    text = employeeName.ifBlank { "NAMA KARYAWAN" }.uppercase(),
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = Color(0xFF0F172A),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    letterSpacing = 0.5.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )

                                // 3. _______ (Garis pemisah bawah nama)
                                Spacer(Modifier.height(3.dp))
                                Box(
                                    modifier = Modifier
                                        .width(130.dp)
                                        .height(1.5.dp)
                                        .background(Color(0xFF0F172A))
                                )

                                // 4. {NIP}
                                Spacer(Modifier.height(3.dp))
                                val formattedNip = remember(nip) {
                                    if (nip.contains("NIP", ignoreCase = true)) nip else "NIP. $nip"
                                }
                                Text(
                                    text = formattedNip,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF334155),
                                    textAlign = TextAlign.Center
                                )

                                // 5. {JABATAN - nama project} (Tanpa bungkus kartu / kotak)
                                Spacer(Modifier.height(5.dp))
                                val jobAndProject = remember(jobTitle, siteName) {
                                    val role = jobTitle.ifBlank { "SECURITY OFFICER" }.trim()
                                    val project = siteName.takeIf { it.isNotBlank() && it != "-" }?.trim().orEmpty()
                                    if (project.isNotBlank()) "$role - $project".uppercase() else role.uppercase()
                                }
                                Text(
                                    text = jobAndProject,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E3A8A),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }

                            // Bottom spacing clearing corporate waves footer (y=1200..1536 = ~22%)
                            Spacer(Modifier.weight(0.22f))
                        }
                    }
                }
            } else {
                // Back Side (mirrored horizontally with graphicsLayer { rotationY = 180f } so text is upright)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationY = 180f }
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(18.dp),
                        shadowElevation = 8.dp,
                        color = Color(0xFF0B192C),
                        border = BorderStroke(1.dp, Color(0xFF334155))
                    ) {
                        Image(
                            painter = painterResource(R.drawable.id_card_back),
                            contentDescription = "ID Card Belakang",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Tap hint
        Text(
            text = "💡 Sentuh kartu atau tombol untuk membalik posisi depan/belakang",
            fontSize = 11.sp,
            color = Color(0xFF64748B),
            textAlign = TextAlign.Center
        )

        // 3. Card Detail Information Panel
        AttendancePanel {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Rincian Kartu Identitas",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = AttendanceColors.Navy
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFECFDF5),
                        border = BorderStroke(1.dp, Color(0xFFA7F3D0))
                    ) {
                        Text(
                            text = "● AKTIF",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF047857),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFF1F5F9))

                IdCardDetailItem("Nama Lengkap", employeeName)
                IdCardDetailItem("Nomor Induk Pegawai (NIP)", nip)
                IdCardDetailItem("Jabatan / Posisi", jobTitle)
                IdCardDetailItem("Penempatan / Project", siteName)
                if (clientName.isNotBlank() && clientName != "-") {
                    IdCardDetailItem("Klien / Mitra", clientName)
                }
                IdCardDetailItem("Penerbit Resmi", "PT. Grup Mitra Indonesia")

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { isFlipped = !isFlipped },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AttendanceColors.Navy)
                    ) {
                        Text(
                            text = if (isFlipped) "Lihat Depan" else "Lihat Belakang",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = AttendanceColors.Navy
                        )
                    }
                    Button(
                        onClick = onTakeSelfie,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal)
                    ) {
                        Text(
                            text = "Perbarui Foto",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IdCardDetailItem(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = Color(0xFF64748B),
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value.ifBlank { "-" },
            fontSize = 12.sp,
            color = Color(0xFF0F172A),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 200.dp)
        )
    }
}

/* -------------------------------------------------------------------------- */
/* 7. HALAMAN REPORT & ANTREAN (2 Tab: Laporan Kehadiran & Antrean Offline)   */
/* -------------------------------------------------------------------------- */

/* -------------------------------------------------------------------------- */
/* Document KPI Components (Marquee Status & 2x2 Static Storage Usage Grid)    */
/* -------------------------------------------------------------------------- */
@Composable
private fun DocumentKpiCard(
    label: String,
    status: String,
    modifier: Modifier = Modifier,
) {
    val isGood = status.lowercase() in listOf("verified", "available", "tersedia", "tercatat", "aktif")
    val isPending = status.lowercase() in listOf("pending", "unverified")
    val stripColor = if (isGood) Color(0xFF10B981) else if (isPending) Color(0xFFF59E0B) else Color(0xFFEF4444)
    val badgeBg = if (isGood) Color(0xFF10B981).copy(alpha = 0.12f) else if (isPending) Color(0xFFF59E0B).copy(alpha = 0.12f) else Color(0xFFEF4444).copy(alpha = 0.12f)
    val badgeText = if (isGood) Color(0xFF059669) else if (isPending) Color(0xFFD97706) else Color(0xFFDC2626)
    val subtext = if (isGood) "Terverifikasi / Aktif" else if (isPending) "Menunggu Validasi" else "Perlu Dilengkapi"

    Surface(
        modifier = modifier.height(105.dp),
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(stripColor, stripColor.copy(alpha = 0.6f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label.uppercase(),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = AttendanceColors.Muted,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = status.uppercase(),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        maxLines = 1
                    )
                }
                Text(
                    text = subtext,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AttendanceColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DocumentStatusMarqueePanel(
    items: List<PersonalArchiveItem>,
    verifiedCount: Int,
    totalCount: Int,
) {
    val scrollState = rememberScrollState()
    var isInteracting by remember { mutableStateOf(false) }
    var lastInteractionEpochMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isInteracting) {
        while (true) {
            val now = System.currentTimeMillis()
            val timeSinceTouch = now - lastInteractionEpochMs
            if (!isInteracting && (lastInteractionEpochMs == 0L || timeSinceTouch >= 4000L)) {
                if (scrollState.maxValue > 0) {
                    val halfMax = scrollState.maxValue / 2
                    if (halfMax > 0 && scrollState.value >= halfMax) {
                        scrollState.scrollTo(scrollState.value - halfMax)
                    } else {
                        scrollState.scrollBy(0.55f)
                    }
                }
                delay(16L)
            } else {
                delay(100L)
            }
        }
    }

    AttendancePanel {
        Column(
            modifier = Modifier.padding(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981))
                    )
                    Text(
                        "DOCUMENT STATUS",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = AttendanceColors.Navy,
                        letterSpacing = 0.5.sp
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Text(
                        "$verifiedCount/$totalCount Berkas Terverifikasi",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F766E),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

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
                            isInteracting = false
                        }
                    }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState)
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(2) {
                        items.forEach { item ->
                            DocumentKpiCard(
                                label = item.label,
                                status = item.status,
                                modifier = Modifier.width(148.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageKpiCard(
    title: String,
    value: String,
    subtext: String,
    accentGradient: List<Color>,
    icon: AttendanceGlyph,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.height(70.dp),
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF8FAFC),
        shadowElevation = 1.5.dp,
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Brush.linearGradient(accentGradient))
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = AttendanceColors.Muted,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    AttendanceIcon(icon, Modifier.size(13.dp), iconTint)
                }
                Text(
                    text = value,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AttendanceColors.Navy,
                    lineHeight = 20.sp
                )
                Text(
                    text = subtext,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AttendanceColors.Muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StorageUsageGridPanel(
    archiveTotal: Int,
    archiveVerified: Int,
    archivePending: Int,
) {
    AttendancePanel {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF3B82F6))
                    )
                    Text(
                        "STORAGE USAGE & VAULT",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = AttendanceColors.Navy,
                        letterSpacing = 0.5.sp
                    )
                }
                Text(
                    "Cloud Sync • Aktif",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF2563EB)
                )
            }

            // 2 Rows x 2 Columns Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Row 1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // KPI 1: Blue Strip - Total Arsip
                    StorageKpiCard(
                        title = "TOTAL ARSIP",
                        value = archiveTotal.toString(),
                        subtext = "Berkas digital",
                        accentGradient = listOf(Color(0xFF3B82F6), Color(0xFF60A5FA)),
                        icon = AttendanceGlyph.Records,
                        iconTint = Color(0xFF2563EB),
                        modifier = Modifier.weight(1f)
                    )
                    // KPI 2: Green Strip - Terverifikasi
                    StorageKpiCard(
                        title = "TERVERIFIKASI",
                        value = archiveVerified.toString(),
                        subtext = "Tervalidasi HRD",
                        accentGradient = listOf(Color(0xFF10B981), Color(0xFF34D399)),
                        icon = AttendanceGlyph.Shield,
                        iconTint = Color(0xFF059669),
                        modifier = Modifier.weight(1f)
                    )
                }
                // Row 2
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // KPI 3: Amber Strip - Pending
                    StorageKpiCard(
                        title = "PENDING UPLOAD",
                        value = archivePending.toString(),
                        subtext = "Menunggu review",
                        accentGradient = listOf(Color(0xFFF59E0B), Color(0xFFFBBF24)),
                        icon = AttendanceGlyph.Document,
                        iconTint = Color(0xFFD97706),
                        modifier = Modifier.weight(1f)
                    )
                    // KPI 4: Purple Strip - Vault Ready
                    val vaultPct = if (archiveTotal > 0) "${(archiveVerified * 100) / archiveTotal}%" else "100%"
                    StorageKpiCard(
                        title = "DIGITAL VAULT",
                        value = vaultPct,
                        subtext = "Tersimpan aman",
                        accentGradient = listOf(Color(0xFF8B5CF6), Color(0xFFA78BFA)),
                        icon = AttendanceGlyph.Apps,
                        iconTint = Color(0xFF7C3AED),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ReportPage(
    today: AttendanceTodayContext?,
    receipt: AttendanceReceipt?,
    accountReference: String,
    onRefresh: () -> Unit,
    onOpenAntrean: () -> Unit = {},
    initialSubTab: String = "laporan"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }

    var activeSubTab by remember(initialSubTab) {
        mutableStateOf(
            when (initialSubTab.lowercase()) {
                "antrean", "outbox" -> "antrean"
                else -> "laporan"
            }
        )
    }

    var summary by remember { mutableStateOf<AttendanceMonthlySummary?>(null) }
    var isLoadingSummary by remember { mutableStateOf(false) }

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd-MM-yyyy") }
    val dayNameFormatter = remember { DateTimeFormatter.ofPattern("EEEE, dd-MM-yyyy", Locale.forLanguageTag("id-ID")) }
    var dailyRecord by remember { mutableStateOf<AttendanceDailyRecord?>(null) }
    var isLoadingDaily by remember { mutableStateOf(false) }
    var reportRecapTab by remember { mutableStateOf("harian") } // "harian" | "bulanan"
    var tablePage by remember(summary?.period) { mutableStateOf(0) }

    fun loadDaily(date: LocalDate) {
        scope.launch {
            isLoadingDaily = true
            val result: MobileResult<AttendanceDailyRecord> = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.getDailyAttendance(it.accessToken, it.deviceSessionId, date.toString())
                }
            }
            isLoadingDaily = false
            if (result is MobileResult.Success<AttendanceDailyRecord>) {
                dailyRecord = result.value
            } else {
                dailyRecord = null
            }
        }
    }

    fun pickDate(initialDate: LocalDate, onDatePicked: (LocalDate) -> Unit) {
        val today = LocalDate.now()
        val base = if (initialDate.isAfter(today)) today else initialDate
        val dialog = DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                val picked = LocalDate.of(year, month + 1, dayOfMonth)
                onDatePicked(if (picked.isAfter(today)) today else picked)
            },
            base.year,
            base.monthValue - 1,
            base.dayOfMonth
        )
        dialog.datePicker.maxDate = System.currentTimeMillis()
        dialog.show()
    }

    fun loadSummary() {
        scope.launch {
            isLoadingSummary = true
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.getAttendanceSummary(it.accessToken, it.deviceSessionId)
                }
            }
            isLoadingSummary = false
            if (result is MobileResult.Success) {
                summary = result.value
            }
        }
    }

    LaunchedEffect(accountReference) {
        loadSummary()
    }

    LaunchedEffect(selectedDate) {
        loadDaily(selectedDate)
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Sub Header Bar for Core Tab: Report (Only on main Laporan page)
        if (activeSubTab == "laporan") {
            CoreTabSubHeaderBar(
                tag = "REKAPITULASI & LAPORAN",
                title = "Laporan Presensi Kerja",
                badgeText = "● Data Terverifikasi",
                badgeColor = Color(0xFF9EEBCC),
                badgeBgColor = Color(0xFF0D9488).copy(alpha = 0.25f),
                infoIcon = AttendanceGlyph.Chart,
                infoText = "Riwayat & Rekapitulasi",
                siteName = today?.site?.name?.takeIf { it.isNotBlank() } ?: "Kantor Pusat Jakarta",
            )
        }

        // Sub-tab Selector 2 Tab (Laporan Kehadiran | Antrean Offline)
        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    onClick = { activeSubTab = "laporan" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "laporan") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Laporan Kehadiran", fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                            color = if (activeSubTab == "laporan") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "antrean" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "antrean") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Antrean Offline", fontWeight = FontWeight.Bold, fontSize = 12.5.sp,
                            color = if (activeSubTab == "antrean") Color.White else AttendanceColors.Navy)
                    }
                }
            }
        }

        when (activeSubTab) {
            "antrean" -> {
                AntreanPage(accountReference = accountReference, onNavigate = {})
            }
            else -> {
                // Rekapitulasi Kehadiran (1 Panel dengan sub-tab: Harian | Bulanan)
                AttendancePanel(warm = true) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Header Bar Panel dengan Tombol Refresh
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "REKAPITULASI KEHADIRAN",
                                color = AttendanceColors.Gold,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                fontSize = 11.sp
                            )
                            OutlinedButton(
                                onClick = {
                                    onRefresh()
                                    loadSummary()
                                    loadDaily(selectedDate)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                AttendanceIcon(AttendanceGlyph.Refresh, Modifier.size(14.dp), AttendanceColors.Navy)
                                Spacer(Modifier.width(4.dp))
                                Text("Refresh", fontSize = 11.sp)
                            }
                        }

                        // Sub-Tab Switcher: Harian | Bulanan
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp)
                        ) {
                            Row(Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("harian" to "Harian", "bulanan" to "Bulanan").forEach { (tabKey, tabLabel) ->
                                    val isSelected = reportRecapTab == tabKey
                                    Surface(
                                        onClick = { reportRecapTab = tabKey },
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (isSelected) AttendanceColors.Navy else Color.Transparent,
                                        modifier = Modifier.weight(1f).height(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                tabLabel,
                                                fontSize = 12.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (isSelected) Color.White else AttendanceColors.Navy
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (reportRecapTab == "harian") {
                            // TAB 1: REKAP HARIAN
                            Text("Rekapitulasi Kehadiran Hari Ini", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.weight(1f)) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("Jam Masuk", fontSize = 11.sp, color = AttendanceColors.Muted)
                                        Text(today?.checkinTime ?: "—", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF047857))
                                    }
                                }
                                Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.weight(1f)) {
                                    Column(Modifier.padding(12.dp)) {
                                        Text("Jam Pulang", fontSize = 11.sp, color = AttendanceColors.Muted)
                                        Text(today?.checkoutTime ?: "—", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                                    }
                                }
                            }

                            receipt?.let {
                                Notice("Bukti Tanda Terima Server:\n${it.message}\nStatus: ${it.status}\nID: ${it.receiptId}", false)
                            }

                            TextButton(onClick = { activeSubTab = "antrean" }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                Text("Periksa status sinkronisasi antrean >", fontSize = 12.sp, color = AttendanceColors.Teal)
                            }

                            HorizontalDivider(color = Color(0xFFE2E8F0))

                            // Bagian Pencarian Riwayat Kehadiran per Tanggal
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Pencarian Riwayat per Tanggal", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                                if (selectedDate != LocalDate.now()) {
                                    TextButton(
                                        onClick = { selectedDate = LocalDate.now() },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("Hari Ini", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Teal)
                                    }
                                }
                            }

                            // 1 Baris Input Filter Tanggal
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = selectedDate.format(dateFormatter),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Filter Tanggal", fontSize = 11.sp) },
                                    placeholder = { Text("09-09-2026", fontSize = 12.sp) },
                                    trailingIcon = {
                                        AttendanceIcon(AttendanceGlyph.Calendar, Modifier.size(16.dp), AttendanceColors.Navy)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    singleLine = true
                                )
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .clickable {
                                            pickDate(selectedDate) { picked ->
                                                selectedDate = picked
                                            }
                                        }
                                )
                            }

                            // Baris Navigasi: Previous & Next (< H-1 / H+1 >)
                            val canAdvance = selectedDate.isBefore(LocalDate.now())
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { selectedDate = selectedDate.minusDays(1) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Text("< H-1 (${selectedDate.minusDays(1).format(dateFormatter)})", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = { if (canAdvance) selectedDate = selectedDate.plusDays(1) },
                                    enabled = canAdvance,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f).height(40.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Text("H+1 (${selectedDate.plusDays(1).format(dateFormatter)}) >", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            // Detailed Log Card for selectedDate
                            val rec = dailyRecord
                            val isTodaySelected = selectedDate == LocalDate.now()
                            val selectedDateFormattedStr = selectedDate.format(dayNameFormatter)

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(selectedDateFormattedStr, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy)
                                        val (statusText, statusBg, statusFg) = when {
                                            rec?.leaveType != null -> Triple("Izin / Cuti", Color(0xFFFEF3C7), Color(0xFF92400E))
                                            rec?.checkinTime != null -> Triple("Hadir", Color(0xFFD1FAE5), Color(0xFF065F46))
                                            isTodaySelected && today?.checkinTime != null -> Triple("Hadir", Color(0xFFD1FAE5), Color(0xFF065F46))
                                            else -> Triple("Belum Presensi / Libur", Color(0xFFF1F5F9), Color(0xFF64748B))
                                        }
                                        Surface(shape = RoundedCornerShape(6.dp), color = statusBg) {
                                            Text(statusText, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = statusFg)
                                        }
                                    }
                                    HorizontalDivider(color = Color(0xFFE2E8F0))

                                    if (isLoadingDaily) {
                                        Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = AttendanceColors.Teal, modifier = Modifier.size(20.dp))
                                        }
                                    } else {
                                        val checkinStr = rec?.checkinTime ?: (if (isTodaySelected) today?.checkinTime else null) ?: "—"
                                        val checkoutStr = rec?.checkoutTime ?: (if (isTodaySelected) today?.checkoutTime else null) ?: "—"
                                        val siteStr = rec?.siteName ?: (if (isTodaySelected) today?.site?.name else null) ?: "—"

                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Column {
                                                Text("Jam Masuk", fontSize = 11.sp, color = AttendanceColors.Muted)
                                                Text(checkinStr, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF047857))
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text("Jam Pulang", fontSize = 11.sp, color = AttendanceColors.Muted)
                                                Text(checkoutStr, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                                            }
                                        }

                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Lokasi Unit / Site:", fontSize = 11.sp, color = AttendanceColors.Muted)
                                            Text(siteStr, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                                        }

                                        if (rec?.leaveType != null || rec?.leaveReason != null) {
                                            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFF3E8FF), modifier = Modifier.fillMaxWidth()) {
                                                Text(
                                                    "Ket Izin: ${rec.leaveReason ?: rec.leaveType.orEmpty()}",
                                                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF6B21A8)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // TAB 2: REKAP BULANAN
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Statistik Kehadiran Periode Ini", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                                if (summary?.period != null) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0F2FE)) {
                                        Text(
                                            summary?.period.orEmpty(),
                                            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = AttendanceColors.Teal
                                        )
                                    }
                                }
                            }

                            if (isLoadingSummary && summary == null) {
                                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = AttendanceColors.Teal, modifier = Modifier.size(24.dp))
                                }
                            } else {
                                val presentDays = summary?.present ?: 0
                                val lateDays = summary?.late ?: 0
                                val leaveDays = (summary?.izin ?: 0) + (summary?.sakit ?: 0) + (summary?.leave ?: 0)
                                val absentDays = summary?.absent ?: 0

                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MetricMiniCard("Hadir", "$presentDays Hari", Color(0xFF047857), Modifier.weight(1f))
                                    MetricMiniCard("Terlambat", "$lateDays Hari", Color(0xFFDC2626), Modifier.weight(1f))
                                    MetricMiniCard("Izin/Cuti", "$leaveDays Hari", Color(0xFFB45309), Modifier.weight(1f))
                                    MetricMiniCard("Alpha", "$absentDays Hari", AttendanceColors.Navy, Modifier.weight(1f))
                                }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Rincian Periode Berjalan", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy)
                                        HorizontalDivider(color = Color(0xFFE2E8F0))

                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Total Hari Kerja", fontSize = 12.sp, color = AttendanceColors.Muted)
                                            Text("${summary?.workingDays ?: 0} Hari", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Cuti Tahunan", fontSize = 12.sp, color = AttendanceColors.Muted)
                                            Text("${summary?.leave ?: 0} Hari", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Izin Keperluan", fontSize = 12.sp, color = AttendanceColors.Muted)
                                            Text("${summary?.izin ?: 0} Hari", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("Sakit", fontSize = 12.sp, color = AttendanceColors.Muted)
                                            Text("${summary?.sakit ?: 0} Hari", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                        }
                                    }
                                }

                                // Panel Tabel Kehadiran 1 Periode (Paginasi 6 Hari)
                                val daysList = summary?.days.orEmpty()
                                val pageSize = 6
                                val totalTablePages = if (daysList.isEmpty()) 1 else (daysList.size + pageSize - 1) / pageSize
                                val currentTablePage = tablePage.coerceIn(0, totalTablePages - 1)
                                val pagedDays = daysList.drop(currentTablePage * pageSize).take(pageSize)

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                "Tabel Kehadiran 1 Periode",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = AttendanceColors.Navy
                                            )
                                            if (daysList.isNotEmpty()) {
                                                Text(
                                                    "${daysList.size} Hari",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = AttendanceColors.Muted
                                                )
                                            }
                                        }
                                        HorizontalDivider(color = Color(0xFFE2E8F0))

                                        if (daysList.isEmpty()) {
                                            Box(
                                                modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    "Belum ada data kehadiran untuk periode ini.",
                                                    fontSize = 12.sp,
                                                    color = AttendanceColors.Muted
                                                )
                                            }
                                        } else {
                                            // Header Tabel: No | Tanggal | Status | Jam-In | Jam-Out
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(Color(0xFFF8FAFC), shape = RoundedCornerShape(6.dp))
                                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text("No", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                                                Text("Tanggal", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy, modifier = Modifier.weight(1.2f))
                                                Text("Status", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy, modifier = Modifier.weight(1.3f))
                                                Text("Jam-In", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                                Text("Jam-Out", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                                            }

                                            // Rows
                                            pagedDays.forEachIndexed { index, dayItem ->
                                                val rowNumber = currentTablePage * pageSize + index + 1
                                                val (statusLabel, badgeBg, badgeFg) = when (dayItem.status) {
                                                    "hadir" -> Triple(dayItem.statusLabel.ifBlank { "Hadir" }, Color(0xFFD1FAE5), Color(0xFF065F46))
                                                    "telat" -> Triple(dayItem.statusLabel.ifBlank { "Telat" }, Color(0xFFFEE2E2), Color(0xFFB91C1C))
                                                    "sakit" -> Triple(dayItem.statusLabel.ifBlank { "Sakit" }, Color(0xFFFEF3C7), Color(0xFF92400E))
                                                    "cuti" -> Triple(dayItem.statusLabel.ifBlank { "Cuti" }, Color(0xFFE0E7FF), Color(0xFF3730A3))
                                                    "izin" -> Triple(dayItem.statusLabel.ifBlank { "Izin" }, Color(0xFFFDE68A), Color(0xFFB45309))
                                                    "izin_khusus" -> Triple(dayItem.statusLabel.ifBlank { "Izin Khusus" }, Color(0xFFEDE9FE), Color(0xFF5B21B6))
                                                    "libur" -> Triple(dayItem.statusLabel.ifBlank { "Libur" }, Color(0xFFF1F5F9), Color(0xFF64748B))
                                                    else -> Triple(dayItem.statusLabel.ifBlank { "Tidak Hadir" }, Color(0xFFFFE4E6), Color(0xFFBE123C))
                                                }

                                                // Format tanggal dd/MM
                                                val formattedDate = try {
                                                    val parts = dayItem.date.split("-")
                                                    if (parts.size == 3) "${parts[2]}/${parts[1]}" else dayItem.date
                                                } catch (_: Exception) {
                                                    dayItem.date
                                                }

                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 5.dp, horizontal = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text("$rowNumber", fontSize = 11.sp, color = AttendanceColors.Muted, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                                                    Column(modifier = Modifier.weight(1.2f)) {
                                                        Text(formattedDate, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                                                        if (dayItem.dayName.isNotBlank()) {
                                                            Text(dayItem.dayName.take(3), fontSize = 9.5.sp, color = AttendanceColors.Muted)
                                                        }
                                                    }
                                                    Box(modifier = Modifier.weight(1.3f)) {
                                                        Surface(shape = RoundedCornerShape(4.dp), color = badgeBg) {
                                                            Text(
                                                                statusLabel,
                                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                                fontSize = 9.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = badgeFg,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        dayItem.checkin ?: "—",
                                                        fontSize = 11.sp,
                                                        fontWeight = if (dayItem.checkin != null) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (dayItem.status == "telat") Color(0xFFDC2626) else if (dayItem.checkin != null) Color(0xFF047857) else AttendanceColors.Muted,
                                                        modifier = Modifier.weight(1f),
                                                        textAlign = TextAlign.Center
                                                     )
                                                    Text(
                                                        dayItem.checkout ?: "—",
                                                        fontSize = 11.sp,
                                                        fontWeight = if (dayItem.checkout != null) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = if (dayItem.checkout != null) AttendanceColors.Navy else AttendanceColors.Muted,
                                                        modifier = Modifier.weight(1f),
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                                if (index < pagedDays.size - 1) {
                                                    HorizontalDivider(color = Color(0xFFF1F5F9))
                                                }
                                            }

                                            // Paginasi 6 Hari Controls
                                            HorizontalDivider(color = Color(0xFFE2E8F0))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedButton(
                                                    onClick = { if (currentTablePage > 0) tablePage = currentTablePage - 1 },
                                                    enabled = currentTablePage > 0,
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text("< Sebelumnya", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                                Text(
                                                    "Hal ${currentTablePage + 1} / $totalTablePages",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = AttendanceColors.Navy
                                                )
                                                OutlinedButton(
                                                    onClick = { if (currentTablePage < totalTablePages - 1) tablePage = currentTablePage + 1 },
                                                    enabled = currentTablePage < totalTablePages - 1,
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text("Berikutnya >", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AttendanceColors.Teal.copy(alpha = 0.08f),
                                    border = BorderStroke(1.dp, AttendanceColors.Teal.copy(alpha = 0.25f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(16.dp), AttendanceColors.Teal)
                                        Text(
                                            "Data rekapitulasi disinkronkan otomatis dari server payroll & kehadiran.",
                                            fontSize = 11.5.sp,
                                            color = AttendanceColors.Navy
                                        )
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

/* -------------------------------------------------------------------------- */
/* 8. HALAMAN NOTIFIKASI (Wrapper ke JadwalNotifPage tab Info Update)        */
/* -------------------------------------------------------------------------- */
@Composable
internal fun NotifikasiPage(accountReference: String) {
    JadwalNotifPage(today = null, accountReference = accountReference, initialSubTab = "info_update")
}

private fun formatIndoDateTime(raw: String): String {
    if (raw.isBlank()) return "—"
    return try {
        val clean = raw.replace("T", " ").substringBefore("+").substringBefore("Z")
        val parts = clean.split(" ")
        val dateParts = parts[0].split("-")
        val timePart = if (parts.size > 1) parts[1].take(5) else ""
        if (dateParts.size == 3) {
            val d = dateParts[2]
            val m = when (dateParts[1].toIntOrNull()) {
                1 -> "Jan"; 2 -> "Feb"; 3 -> "Mar"; 4 -> "Apr"; 5 -> "Mei"; 6 -> "Jun"
                7 -> "Jul"; 8 -> "Agu"; 9 -> "Sep"; 10 -> "Okt"; 11 -> "Nov"; 12 -> "Des"
                else -> dateParts[1]
            }
            val y = dateParts[0]
            if (timePart.isNotBlank()) "$d $m $y, $timePart" else "$d $m $y"
        } else raw
    } catch (_: Exception) {
        raw
    }
}

/* -------------------------------------------------------------------------- */
/* HELPER COMPONENTS                                                          */
/* -------------------------------------------------------------------------- */
@Composable
private fun MetricMiniCard(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(0.5.dp, Color(0xFFE2E8F0)),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = valueColor)
            Text(label, fontSize = 9.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SalaryRow(label: String, amount: String, isBold: Boolean, customColor: Color? = null) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal, color = if (isBold) AttendanceColors.Navy else AttendanceColors.Muted)
        Text(amount, fontSize = 12.sp, fontWeight = if (isBold) FontWeight.Bold else FontWeight.Medium, color = customColor ?: AttendanceColors.Navy)
    }
}
