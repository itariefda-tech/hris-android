package id.my.feira.app.hris.mobile.attendance

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Bitmap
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var rows by remember { mutableStateOf(emptyList<Pair<OutboxEventEntity, String>>()) }
    var isSyncing by remember { mutableStateOf(false) }

    LaunchedEffect(accountReference) {
        while (true) {
            rows = withContext(Dispatchers.IO) {
                val repository = OutboxRepository.from(context)
                repository.recent(accountReference).map { row ->
                    row to runCatching {
                        repository.decoded(row).optJSONObject("result")?.optString("message").orEmpty()
                    }.getOrDefault("")
                }
            }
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
                    Text("SINKRONISASI OFFLINE", color = AttendanceColors.Gold, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 11.sp)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (rows.any { it.first.state != OutboxState.SYNCED }) Color(0xFFFEF3C7) else Color(0xFFD1FAE5)
                    ) {
                        Text(
                            if (rows.any { it.first.state != OutboxState.SYNCED }) "Perlu Sinkron" else "Semua Tersinkron ✓",
                            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            color = if (rows.any { it.first.state != OutboxState.SYNCED }) Color(0xFF92400E) else Color(0xFF065F46)
                        )
                    }
                }
                Text("Antrean Presensi Perangkat", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                Text(
                    "Bukti presensi yang dibuat saat sinyal lemah atau offline disimpan terenkripsi di penyimpanan lokal dan otomatis dikirim saat koneksi tersedia.",
                    fontSize = 12.sp, color = AttendanceColors.Muted, lineHeight = 16.sp
                )

                // Metrik Row
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val syncedCount = rows.count { it.first.state == OutboxState.SYNCED }
                    val pendingCount = rows.size - syncedCount
                    MetricMiniCard("Total Antrean", "${rows.size}", AttendanceColors.Navy, Modifier.weight(1f))
                    MetricMiniCard("Tersinkron", "$syncedCount", Color(0xFF047857), Modifier.weight(1f))
                    MetricMiniCard("Menunggu", "$pendingCount", Color(0xFFB45309), Modifier.weight(1f))
                }

                // Sync Action Button
                Surface(
                    onClick = {
                        scope.launch {
                            isSyncing = true
                            OutboxWorkScheduler(context).enqueue(accountReference)
                            delay(1500)
                            isSyncing = false
                        }
                    },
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
                        Text(if (isSyncing) "Menghubungkan Server…" else "Sinkronkan Sekarang", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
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
                    Text("Semua bukti presensi Anda telah berhasil diverifikasi oleh cloud server.", fontSize = 12.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center)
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
                    else -> Triple(Color(0xFFFFF4E5), Color(0xFFB45309), "Menunggu Koneksi")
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }

    var scheduleItems by remember { mutableStateOf<List<AttendanceScheduleItem>?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    val todayKey = today?.date ?: LocalDate.now().toString()
    val currentDate = remember(todayKey) { runCatching { LocalDate.parse(todayKey) }.getOrDefault(LocalDate.now()) }

    fun loadSchedule() {
        scope.launch {
            isLoading = scheduleItems == null
            isRefreshing = scheduleItems != null
            errorMessage = null
            val fromDate = currentDate.minusDays(3).toString()
            val toDate = currentDate.plusDays(6).toString()
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.getSchedule(it.accessToken, it.deviceSessionId, fromDate, toDate)
                }
            }
            isLoading = false
            isRefreshing = false
            when (result) {
                is MobileResult.Success -> {
                    scheduleItems = result.value
                    errorMessage = null
                }
                is MobileResult.Failure -> {
                    errorMessage = result.error.message
                }
            }
        }
    }

    LaunchedEffect(accountReference) {
        loadSchedule()
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Hero Shift Hari Ini
        Surface(shape = RoundedCornerShape(22.dp), color = AttendanceColors.Navy) {
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(AttendanceColors.Navy, Color(0xFF124E68), AttendanceColors.Teal)))) {
                HeroArchitecture(Modifier.matchParentSize())
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("SHIFT AKTIF HARI INI", color = Color(0xFFE7C575), fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 11.sp)
                        Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.15f)) {
                            Text(
                                when (today?.dutyStatus) {
                                    DutyStatus.ON_DUTY -> "● Sedang Bekerja"
                                    DutyStatus.SHIFT_CLOSED -> "● Shift Selesai"
                                    else -> "● Siap Bekerja"
                                },
                                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFE3A5)
                            )
                        }
                    }
                    Text(today?.shift?.name?.takeIf { it.isNotBlank() } ?: "Shift Reguler Kantor", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AttendanceIcon(AttendanceGlyph.Clock, Modifier.size(16.dp), Color(0xFF9EEBCC))
                        val start = today?.shift?.startTime?.take(5) ?: "09:00"
                        val end = today?.shift?.endTime?.take(5) ?: "17:30"
                        Text("$start — $end WIB", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCFDFE9))
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.15f), thickness = 0.5.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Penugasan Unit", fontSize = 11.sp, color = Color(0xFFCFDFE9))
                        Text(today?.site?.name ?: "Kantor Pusat Jakarta", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }

        // Kalender Giliran Kerja 10 Hari (3 Hari Lalu, Hari Ini, 6 Hari Kedepan)
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Roster Giliran Kerja (10 Hari)", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AttendanceColors.Navy)
                    OutlinedButton(
                        onClick = { loadSchedule() },
                        enabled = !isLoading && !isRefreshing,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        AttendanceIcon(AttendanceGlyph.Refresh, Modifier.size(14.dp), AttendanceColors.Navy)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRefreshing) "Memuat…" else "Refresh", fontSize = 11.sp)
                    }
                }
                Text("Jadwal resmi 10 hari (3 hari lalu, hari ini, dan 6 hari ke depan) sinkron dari server HRIS.", fontSize = 12.sp, color = AttendanceColors.Muted)

                if (isLoading) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AttendanceColors.Teal, modifier = Modifier.size(32.dp))
                    }
                } else if (errorMessage != null && scheduleItems == null) {
                    Notice("Gagal memuat jadwal: $errorMessage", true)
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
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                        }
                    } else {
                        list.forEach { item ->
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
                                                Text(dayName.take(3).uppercase(), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                Text("${itemDate?.dayOfMonth ?: item.date.takeLast(2)}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                            }
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                shiftTitle,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = if (isPast && !isToday) AttendanceColors.Muted else AttendanceColors.Navy
                                            )
                                            Text(timeStr, fontSize = 11.sp, color = AttendanceColors.Muted)
                                            if (!item.siteName.isNullOrBlank()) {
                                                Text(item.siteName, fontSize = 10.sp, color = AttendanceColors.Teal)
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = pillBg
                                    ) {
                                        Text(
                                            pillText,
                                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                            color = pillFg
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
/* 3. HALAMAN IZIN (Permohonan Cuti, Sakit, & Izin)                           */
/* -------------------------------------------------------------------------- */
@Composable
internal fun IzinPage(accountReference: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }
    var activeSubTab by remember { mutableStateOf("form") } // "form" | "history"

    var selectedType by remember { mutableStateOf("annual") }
    var selectedDateFrom by remember { mutableStateOf<LocalDate?>(null) }
    var selectedDateTo by remember { mutableStateOf<LocalDate?>(null) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd-MM-yyyy") }
    val dateFromDisplay = selectedDateFrom?.format(dateFormatter).orEmpty()
    val dateToDisplay = selectedDateTo?.format(dateFormatter).orEmpty()

    var reason by remember { mutableStateOf("") }
    var attachmentBase64 by remember { mutableStateOf<String?>(null) }
    var attachmentName by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    var leaveHistory by remember { mutableStateOf<List<AttendanceLeaveItem>?>(null) }
    var isLoadingHistory by remember { mutableStateOf(false) }
    var historyError by remember { mutableStateOf<String?>(null) }

    fun pickDate(initialDate: LocalDate?, onDatePicked: (LocalDate) -> Unit) {
        val base = initialDate ?: LocalDate.now()
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                onDatePicked(LocalDate.of(year, month + 1, dayOfMonth))
            },
            base.year,
            base.monthValue - 1,
            base.dayOfMonth
        ).show()
    }

    fun loadHistory() {
        scope.launch {
            isLoadingHistory = true
            historyError = null
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.getLeaveRequests(it.accessToken, it.deviceSessionId)
                }
            }
            isLoadingHistory = false
            when (result) {
                is MobileResult.Success -> {
                    leaveHistory = result.value
                    historyError = null
                }
                is MobileResult.Failure -> {
                    historyError = result.error.message
                }
            }
        }
    }

    LaunchedEffect(activeSubTab) {
        if (activeSubTab == "history" && leaveHistory == null) {
            loadHistory()
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var len: Int
                            while (input.read(buf).also { len = it } > 0) {
                                out.write(buf, 0, len)
                            }
                            out.toByteArray()
                        }
                    } ?: error("Gagal membaca dokumen.")
                    require(bytes.size <= 2 * 1024 * 1024) { "Ukuran dokumen maksimal 2 MB." }
                    attachmentBase64 = "data:application/pdf;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                    attachmentName = "Dokumen terlampir (${bytes.size / 1024} KB) ✓"
                    feedbackMessage = null
                } catch (e: Exception) {
                    feedbackMessage = e.message ?: "Lampiran tidak dapat dibaca."
                    isError = true
                }
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Sub-tab Selector
        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
            Row(Modifier.fillMaxWidth().padding(4.dp)) {
                Surface(
                    onClick = { activeSubTab = "form" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "form") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Formulir Izin", fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            color = if (activeSubTab == "form") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "history" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "history") AttendanceColors.Teal else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Riwayat Pengajuan", fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            color = if (activeSubTab == "history") Color.White else AttendanceColors.Navy)
                    }
                }
            }
        }

        if (activeSubTab == "form") {
            AttendancePanel(warm = true) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Permohonan Izin / Cuti Kerja", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = AttendanceColors.Navy)
                    Text("Pilih jenis izin, tentukan periode tanggal, dan sertakan surat pendukung bila diperlukan.", fontSize = 12.sp, color = AttendanceColors.Muted)

                    // Type Chips (Tanpa Upah di-hide)
                    Text("Jenis Izin / Ketidakhadiran", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                    val leaveTypes = listOf(
                        "annual" to "Cuti Tahunan",
                        "sakit" to "Sakit",
                        "izin" to "Izin Pribadi",
                        "special" to "Cuti Khusus"
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        leaveTypes.forEach { (id, label) ->
                            val isSelected = selectedType == id
                            Surface(
                                onClick = { selectedType = id },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) AttendanceColors.Navy else Color.White,
                                border = BorderStroke(1.dp, if (isSelected) AttendanceColors.Navy else Color(0xFFCBD5E1))
                            ) {
                                Text(
                                    label,
                                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else AttendanceColors.Navy
                                )
                            }
                        }
                    }

                    // Input Dates (Pick Date Style)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = dateFromDisplay,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Tgl Mulai", fontSize = 11.sp) },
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
                                        pickDate(selectedDateFrom) { picked ->
                                            selectedDateFrom = picked
                                        }
                                    }
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = dateToDisplay,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Tgl Selesai", fontSize = 11.sp) },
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
                                        pickDate(selectedDateTo ?: selectedDateFrom) { picked ->
                                            selectedDateTo = picked
                                        }
                                    }
                            )
                        }
                    }

                    // Input Reason
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Alasan Lengkap Pengajuan", fontSize = 12.sp) },
                        placeholder = { Text("Contoh: Menghadiri urusan keluarga penting di luar kota.", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().height(90.dp),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Document Picker
                    Surface(
                        onClick = { filePicker.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (attachmentName != null) Color(0xFFECFDF5) else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, if (attachmentName != null) Color(0xFF10B981) else Color(0xFFCBD5E1)),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                            AttendanceIcon(AttendanceGlyph.Document, Modifier.size(16.dp), if (attachmentName != null) Color(0xFF047857) else AttendanceColors.Navy)
                            Spacer(Modifier.width(6.dp))
                            Text(attachmentName ?: "Tambah Dokumen / Surat Dokter (Maks 2MB)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                color = if (attachmentName != null) Color(0xFF047857) else AttendanceColors.Navy)
                        }
                    }

                    feedbackMessage?.let { Notice(it, isError) }

                    // Submit Button
                    Button(
                        onClick = {
                            if (selectedDateFrom == null || reason.isBlank()) {
                                feedbackMessage = "Harap tentukan tanggal mulai dan alasan pengajuan."
                                isError = true
                                return@Button
                            }
                            isSubmitting = true
                            isError = false
                            scope.launch {
                                val body = JSONObject().apply {
                                    put("client_event_id", UUID.randomUUID().toString())
                                    put("permission_type", selectedType)
                                    put("date_from", selectedDateFrom.toString())
                                    put("date_to", (selectedDateTo ?: selectedDateFrom).toString())
                                    put("reason", reason)
                                    attachmentBase64?.let { put("attachment_base64", it) }
                                }
                                val result = withContext(Dispatchers.IO) {
                                    runtime.auth.authorized(accountReference) {
                                        runtime.api.employeeRequest("POST", "/leave/requests", body, it.accessToken, it.deviceSessionId)
                                    }
                                }
                                isSubmitting = false
                                when (result) {
                                    is MobileResult.Success -> {
                                        feedbackMessage = "Pengajuan izin berhasil dikirim ke HRIS."
                                        isError = false
                                        selectedDateFrom = null
                                        selectedDateTo = null
                                        reason = ""
                                        attachmentBase64 = null
                                        attachmentName = null
                                        loadHistory()
                                    }
                                    is MobileResult.Failure -> {
                                        feedbackMessage = result.error.message
                                        isError = true
                                    }
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(if (isSubmitting) "Mengirimkan…" else "Kirim Pengajuan Izin", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        } else {
            // History
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Daftar Pengajuan Izin & Cuti", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                    OutlinedButton(onClick = { loadHistory() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                        AttendanceIcon(AttendanceGlyph.Refresh, Modifier.size(12.dp), AttendanceColors.Navy)
                        Spacer(Modifier.width(4.dp))
                        Text("Perbarui", fontSize = 11.sp)
                    }
                }

                if (isLoadingHistory && leaveHistory == null) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AttendanceColors.Teal, modifier = Modifier.size(28.dp))
                        }
                    }
                } else if (leaveHistory.isNullOrEmpty()) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AttendanceIcon(AttendanceGlyph.Document, Modifier.size(32.dp), AttendanceColors.Muted)
                            Text("Belum Ada Riwayat Izin", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                            Text("Pengajuan izin atau cuti yang telah diajukan akan tercatat di sini.", fontSize = 12.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center)
                        }
                    }
                } else {
                    leaveHistory.orEmpty().forEach { item ->
                        val (statusText, statusBg, statusColor) = when (item.status.uppercase()) {
                            "APPROVED" -> Triple("Disetujui ✓", Color(0xFFE6F4EA), Color(0xFF137333))
                            "REJECTED" -> Triple("Ditolak", Color(0xFFFCE8E6), Color(0xFFC5221F))
                            else -> Triple("Menunggu Review", Color(0xFFFEF3C7), Color(0xFF92400E))
                        }
                        val typeLabel = when (item.leaveType.lowercase()) {
                            "annual" -> "Cuti Tahunan"
                            "sakit" -> "Sakit"
                            "izin" -> "Izin Pribadi"
                            "special" -> "Cuti Khusus"
                            else -> item.leaveType.replaceFirstChar { it.uppercase() }
                        }
                        fun formatIsoToDisplay(isoDate: String): String = runCatching {
                            LocalDate.parse(isoDate).format(dateFormatter)
                        }.getOrDefault(isoDate)

                        val fromDisp = formatIsoToDisplay(item.dateFrom)
                        val toDisp = formatIsoToDisplay(item.dateTo)
                        val dateDisplay = if (item.dateFrom == item.dateTo || item.dateTo.isBlank()) fromDisp else "$fromDisp – $toDisp"

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(typeLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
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
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/* 4. HALAMAN KOREKSI (Regularisasi Jam Masuk / Pulang)                       */
/* -------------------------------------------------------------------------- */
@Composable
internal fun KoreksiPage(accountReference: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }
    var activeSubTab by remember { mutableStateOf("form") } // "form" | "history"

    var selectedType by remember { mutableStateOf("missing_checkin") }
    var selectedWorkDate by remember { mutableStateOf<LocalDate?>(null) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd-MM-yyyy") }
    val workDateDisplay = selectedWorkDate?.format(dateFormatter).orEmpty()
    var actualTime by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    var regularizations by remember { mutableStateOf<List<AttendanceRegularizationItem>?>(null) }
    var isLoadingHistory by remember { mutableStateOf(false) }
    var historyError by remember { mutableStateOf<String?>(null) }

    fun pickDate(initialDate: LocalDate?, onDatePicked: (LocalDate) -> Unit) {
        val base = initialDate ?: LocalDate.now()
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                onDatePicked(LocalDate.of(year, month + 1, dayOfMonth))
            },
            base.year,
            base.monthValue - 1,
            base.dayOfMonth
        ).show()
    }

    fun pickTime(initialTimeStr: String, onTimePicked: (String) -> Unit) {
        val parts = initialTimeStr.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 30
        TimePickerDialog(
            context,
            { _, h, m ->
                onTimePicked("%02d:%02d".format(h, m))
            },
            hour,
            minute,
            true
        ).show()
    }

    fun loadHistory() {
        scope.launch {
            isLoadingHistory = true
            historyError = null
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.getRegularizations(it.accessToken, it.deviceSessionId)
                }
            }
            isLoadingHistory = false
            when (result) {
                is MobileResult.Success -> {
                    regularizations = result.value
                    historyError = null
                }
                is MobileResult.Failure -> {
                    historyError = result.error.message
                }
            }
        }
    }

    LaunchedEffect(activeSubTab) {
        if (activeSubTab == "history" && regularizations == null) {
            loadHistory()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Sub-tab Selector
        Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
            Row(Modifier.fillMaxWidth().padding(4.dp)) {
                Surface(
                    onClick = { activeSubTab = "form" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "form") AttendanceColors.Navy else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Formulir Koreksi", fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            color = if (activeSubTab == "form") Color.White else AttendanceColors.Navy)
                    }
                }
                Surface(
                    onClick = { activeSubTab = "history" },
                    shape = RoundedCornerShape(10.dp),
                    color = if (activeSubTab == "history") AttendanceColors.Navy else Color.Transparent,
                    modifier = Modifier.weight(1f).height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("Riwayat Koreksi", fontWeight = FontWeight.Bold, fontSize = 13.sp,
                            color = if (activeSubTab == "history") Color.White else AttendanceColors.Navy)
                    }
                }
            }
        }

        if (activeSubTab == "form") {
            AttendancePanel(warm = true) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Pengajuan Koreksi Presensi", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = AttendanceColors.Navy)
                    Text("Gunakan untuk mengajukan koreksi bila terjadi lupa check-in/check-out atau kendala operasional lapangan.", fontSize = 12.sp, color = AttendanceColors.Muted)

                    // Chips Tipe Koreksi
                    Text("Jenis Koreksi", fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = AttendanceColors.Navy)
                    val regularizationsList = listOf(
                        "missing_checkin" to "Lupa Masuk",
                        "missing_checkout" to "Lupa Pulang",
                        "update_checkin" to "Koreksi Masuk",
                        "update_checkout" to "Koreksi Pulang"
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        regularizationsList.forEach { (id, label) ->
                            val isSelected = selectedType == id
                            Surface(
                                onClick = { selectedType = id },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) AttendanceColors.Navy else Color.White,
                                border = BorderStroke(1.dp, if (isSelected) AttendanceColors.Navy else Color(0xFFCBD5E1))
                            ) {
                                Text(
                                    label,
                                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) Color.White else AttendanceColors.Navy
                                )
                            }
                        }
                    }

                    // Inputs Tanggal & Jam (Pick Date & Pick Jam Style)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(modifier = Modifier.weight(1.3f)) {
                            OutlinedTextField(
                                value = workDateDisplay,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Tanggal", fontSize = 11.sp) },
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
                                        pickDate(selectedWorkDate) { picked ->
                                            selectedWorkDate = picked
                                        }
                                    }
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedTextField(
                                value = actualTime,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Jam", fontSize = 11.sp) },
                                placeholder = { Text("08:30", fontSize = 12.sp) },
                                trailingIcon = {
                                    AttendanceIcon(AttendanceGlyph.Clock, Modifier.size(16.dp), AttendanceColors.Navy)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .clickable {
                                        pickTime(actualTime) { picked ->
                                            actualTime = picked
                                        }
                                    }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Alasan Koreksi Jam", fontSize = 12.sp) },
                        placeholder = { Text("Contoh: Bertugas langsung di lapangan mendadak bersama tim.", fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth().height(90.dp),
                        shape = RoundedCornerShape(12.dp)
                    )

                    feedbackMessage?.let { Notice(it, isError) }

                    Button(
                        onClick = {
                            if (selectedWorkDate == null || actualTime.isBlank() || reason.isBlank()) {
                                feedbackMessage = "Lengkapi tanggal, jam, dan alasan koreksi."
                                isError = true
                                return@Button
                            }
                            isSubmitting = true
                            isError = false
                            scope.launch {
                                val body = JSONObject().apply {
                                    put("client_event_id", UUID.randomUUID().toString())
                                    put("regularization_type", selectedType)
                                    put("date", selectedWorkDate.toString())
                                    put("time", actualTime)
                                    put("reason", reason)
                                }
                                val result = withContext(Dispatchers.IO) {
                                    runtime.auth.authorized(accountReference) {
                                        runtime.api.employeeRequest("POST", "/regularizations", body, it.accessToken, it.deviceSessionId)
                                    }
                                }
                                isSubmitting = false
                                when (result) {
                                    is MobileResult.Success -> {
                                        feedbackMessage = "Pengajuan koreksi jam berhasil dikirim ke atasan."
                                        isError = false
                                        selectedWorkDate = null
                                        actualTime = ""
                                        reason = ""
                                        loadHistory()
                                    }
                                    is MobileResult.Failure -> {
                                        feedbackMessage = result.error.message
                                        isError = true
                                    }
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Navy),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(if (isSubmitting) "Memproses…" else "Kirim Pengajuan Koreksi", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        } else {
            // History
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Daftar Riwayat Koreksi", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                    OutlinedButton(onClick = { loadHistory() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                        AttendanceIcon(AttendanceGlyph.Refresh, Modifier.size(12.dp), AttendanceColors.Navy)
                        Spacer(Modifier.width(4.dp))
                        Text("Perbarui", fontSize = 11.sp)
                    }
                }

                if (isLoadingHistory && regularizations == null) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AttendanceColors.Navy, modifier = Modifier.size(28.dp))
                        }
                    }
                } else if (regularizations.isNullOrEmpty()) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AttendanceIcon(AttendanceGlyph.Clock, Modifier.size(32.dp), AttendanceColors.Muted)
                            Text("Belum Ada Riwayat Koreksi", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                            Text("Pengajuan koreksi presensi yang diajukan ke atasan akan tercatat di sini.", fontSize = 12.sp, color = AttendanceColors.Muted, textAlign = TextAlign.Center)
                        }
                    }
                } else {
                    regularizations.orEmpty().forEach { item ->
                        val (statusText, statusBg, statusColor) = when (item.status.uppercase()) {
                            "APPROVED" -> Triple("Disetujui ✓", Color(0xFFE6F4EA), Color(0xFF137333))
                            "REJECTED" -> Triple("Ditolak", Color(0xFFFCE8E6), Color(0xFFC5221F))
                            else -> Triple("Menunggu Approval", Color(0xFFFEF3C7), Color(0xFF92400E))
                        }
                        val typeLabel = when (item.correctionType.lowercase()) {
                            "missing_checkin" -> "Lupa Masuk"
                            "missing_checkout" -> "Lupa Pulang"
                            "update_checkin" -> "Koreksi Masuk"
                            "update_checkout" -> "Koreksi Pulang"
                            else -> item.correctionType.replaceFirstChar { it.uppercase() }
                        }
                        val workDateFormatted = runCatching {
                            LocalDate.parse(item.workDate).format(dateFormatter)
                        }.getOrDefault(item.workDate)

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE5E7EB)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(typeLabel, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                                    Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                                        Text(statusText, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = statusColor)
                                    }
                                }
                                Text("Tanggal Kerja: $workDateFormatted", fontSize = 12.sp, color = AttendanceColors.Muted)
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

/* -------------------------------------------------------------------------- */
/* 5. HALAMAN GAJI (Slip Gaji Eksekutif & Payroll)                           */
/* -------------------------------------------------------------------------- */
@Composable
internal fun GajiPage(accountReference: String) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Confidential Header Notice
        Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFFEF3C7), border = BorderStroke(1.dp, Color(0xFFFCD34D)), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(20.dp), Color(0xFF92400E))
                Text("DOKUMEN RAHASIA & PRIBADI • HANYA DITAMPILKAN DI APLIKASI", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF92400E), letterSpacing = 0.5.sp)
            }
        }

        // Hero Net Salary Card
        Surface(shape = RoundedCornerShape(22.dp), color = AttendanceColors.Navy) {
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(AttendanceColors.Navy, Color(0xFF1E3A8A), AttendanceColors.Teal)))) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("GAJI BERSIH (TAKE HOME PAY)", color = Color(0xFFE7C575), fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 11.sp)
                            Text("**", color = Color(0xFFEF4444), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF10B981).copy(alpha = 0.25f)) {
                            Text("Telah Ditransfer ✓", Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6EE7B7))
                        }
                    }
                    Text("Rp 8.750.000", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text("Periode Pembayaran: September 2026 • Rekening Payroll Mandiri/BCA", fontSize = 11.5.sp, color = Color(0xFFCFDFE9))
                }
            }
        }

        Notice("** Seluruh nilai nominal slip gaji, rincian tunjangan, dan potongan di halaman ini adalah data Mock.", false)

        // Breakdown Penerimaan & Potongan
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Rincian Komponen Payroll", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                    Text("**", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = Color(0xFFEF4444))
                }
                HorizontalDivider(color = Color(0xFFF1F5F9))

                SalaryRow("Gaji Pokok", "Rp 6.500.000", false)
                SalaryRow("Tunjangan Jabatan & Keahlian", "Rp 1.250.000", false)
                SalaryRow("Tunjangan Operasional & Transport", "Rp 1.500.000", false)
                SalaryRow("Total Penerimaan Kotor (Bruto)", "Rp 9.250.000", true, AttendanceColors.Teal)

                HorizontalDivider(color = Color(0xFFF1F5F9))
                SalaryRow("Potongan BPJS Ketenagakerjaan", "- Rp 260.000", false, Color(0xFFDC2626))
                SalaryRow("Potongan BPJS Kesehatan", "- Rp 65.000", false, Color(0xFFDC2626))
                SalaryRow("Potongan PPh 21", "- Rp 175.000", false, Color(0xFFDC2626))
                SalaryRow("Total Potongan", "- Rp 500.000", true, Color(0xFFDC2626))

                HorizontalDivider(color = Color(0xFFF1F5F9))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Ringkasan Presensi:", fontSize = 11.sp, color = AttendanceColors.Muted)
                    Text("22 Hari Kerja • 21 Hadir • 1 Cuti", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                }
            }
        }

        // Riwayat Slip Gaji Sebelumnya
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Riwayat Slip Gaji", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                    Text("**", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = Color(0xFFEF4444))
                }
                listOf("Agustus 2026" to "Rp 8.750.000", "Juli 2026" to "Rp 8.620.000", "Juni 2026" to "Rp 8.750.000").forEach { (period, amount) ->
                    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Slip $period", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy)
                                Text("Dipublikasikan akhir bulan", fontSize = 10.sp, color = AttendanceColors.Muted)
                            }
                            Text(amount, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = AttendanceColors.Teal)
                        }
                    }
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/* 6. HALAMAN DATA RECORD (Arsip Biometrik & Jejak Digital Presensi)          */
/* -------------------------------------------------------------------------- */
@Composable
internal fun DataRecordPage(
    today: AttendanceTodayContext?,
    selfieBitmap: Bitmap?,
    accountReference: String,
    receipt: AttendanceReceipt?,
    onTakeSelfie: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    var localEvents by remember { mutableStateOf(emptyList<OutboxEventEntity>()) }

    LaunchedEffect(accountReference) {
        withContext(Dispatchers.IO) {
            val repository = OutboxRepository.from(context)
            localEvents = repository.recent(accountReference)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Hero Biometric & Device Binding Status
        Surface(shape = RoundedCornerShape(22.dp), color = AttendanceColors.Navy) {
            Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(AttendanceColors.Navy, Color(0xFF134E5E), AttendanceColors.Teal)))) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("IDENTITAS & ARSIP BIOMETRIK", color = Color(0xFFE7C575), fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 11.sp)
                        Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFF10B981).copy(alpha = 0.2f)) {
                            Text("Hardware Terikat ✓", Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6EE7B7))
                        }
                    }
                    Text("Jejak Digital Presensi Terverifikasi", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text("Foto selfie biometrik dan koordinat GPS diikat dengan kunci kriptografi Android Keystore perangkat fisik Anda.", fontSize = 11.5.sp, color = Color(0xFFCFDFE9))

                    HorizontalDivider(color = Color.White.copy(alpha = 0.15f), thickness = 0.5.dp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Perangkat Resmi:", fontSize = 11.sp, color = Color(0xFFCFDFE9))
                        Text("${Build.MANUFACTURER.uppercase()} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }

        // Arsip Foto Selfie Terakhir
        AttendancePanel(warm = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ARSIP FOTO SELFIE HARI INI", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AttendanceColors.Gold)
                    Text(if (selfieBitmap != null) "Tersedia ✓" else "Belum Diambil", fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        color = if (selfieBitmap != null) Color(0xFF047857) else AttendanceColors.Muted)
                }

                if (selfieBitmap != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            bitmap = selfieBitmap.asImageBitmap(),
                            contentDescription = "Foto Selfie Terdaftar",
                            modifier = Modifier.size(80.dp).clip(RoundedCornerShape(14.dp)).border(2.dp, AttendanceColors.Teal, RoundedCornerShape(14.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Selfie Biometrik Presensi", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                            Text("Waktu: ${today?.checkinTime ?: "Hari ini"}", fontSize = 11.sp, color = AttendanceColors.Muted)
                            Text("Lokasi: ${today?.site?.name ?: "Head Office"}", fontSize = 11.sp, color = AttendanceColors.Muted)
                            Text("Status: Face Verification Passed", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF047857))
                        }
                    }
                } else {
                    Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFF1F5F9), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AttendanceIcon(AttendanceGlyph.Camera, Modifier.size(32.dp), AttendanceColors.Navy.copy(alpha = 0.4f))
                            Text("Belum ada foto selfie sesi aktif", fontSize = 12.sp, color = AttendanceColors.Muted)
                            OutlinedButton(onClick = onTakeSelfie, shape = RoundedCornerShape(10.dp)) {
                                Text("Buka Kamera Selfie", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Log Jejak Digital Presensi
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Log Jejak Audit Presensi", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                }
                Text("Daftar arsip transaksi presensi terenkripsi di penyimpanan lokal perangkat:", fontSize = 12.sp, color = AttendanceColors.Muted)

                if (localEvents.isNotEmpty()) {
                    localEvents.take(5).forEach { ev ->
                        val actionName = if (ev.operationType.contains("checkin", ignoreCase = true)) {
                            "Presensi Masuk"
                        } else if (ev.operationType.contains("checkout", ignoreCase = true)) {
                            "Presensi Pulang"
                        } else {
                            ev.operationType
                        }
                        val (statusText, statusColor) = when (ev.state) {
                            OutboxState.SYNCED -> "Tersinkron ✓" to Color(0xFF047857)
                            OutboxState.PENDING_SYNC, OutboxState.LOCAL_SAVED, OutboxState.SYNCING, OutboxState.RETRYING ->
                                "Menunggu Sinkron" to Color(0xFFB45309)
                            else -> "Gagal" to Color(0xFFDC2626)
                        }
                        val payload = runCatching { JSONObject(ev.requestJson) }.getOrNull()
                        val timeStr = payload?.optString("time").orEmpty()
                        val dateStr = payload?.optString("date").orEmpty()
                        val detailInfo = if (dateStr.isNotBlank()) "$dateStr $timeStr".trim() else "ID: ${ev.clientEventId.take(8)}"

                        Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(actionName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy)
                                    Text(detailInfo, fontSize = 10.5.sp, color = AttendanceColors.Muted)
                                }
                                Text(statusText, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = statusColor)
                            }
                        }
                    }
                } else {
                    listOf(
                        Triple("Presensi Masuk", today?.checkinTime ?: "Belum Dicatat", if (today?.checkinTime != null) "Tercatat" else "Belum Masuk"),
                        Triple("Presensi Pulang", today?.checkoutTime ?: "Belum Dicatat", if (today?.checkoutTime != null) "Tercatat" else "Belum Pulang")
                    ).forEach { (event, time, note) ->
                        Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(event, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy)
                                    Text(note, fontSize = 11.sp, color = AttendanceColors.Muted)
                                }
                                Text(time, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Teal)
                            }
                        }
                    }
                }

                receipt?.let {
                    Notice("Tanda Terima Server:\nID: ${it.receiptId}\nWaktu: ${it.occurredAt}\nStatus: ${it.status}", false)
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/* 7. HALAMAN REPORT (Rekapitulasi Kehadiran)                                 */
/* -------------------------------------------------------------------------- */
@Composable
internal fun ReportPage(
    today: AttendanceTodayContext?,
    receipt: AttendanceReceipt?,
    accountReference: String,
    onRefresh: () -> Unit,
    onOpenAntrean: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }
    var summary by remember { mutableStateOf<AttendanceMonthlySummary?>(null) }
    var isLoadingSummary by remember { mutableStateOf(false) }

    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd-MM-yyyy") }
    val dayNameFormatter = remember { DateTimeFormatter.ofPattern("EEEE, dd-MM-yyyy", Locale.forLanguageTag("id-ID")) }
    var dailyRecord by remember { mutableStateOf<AttendanceDailyRecord?>(null) }
    var isLoadingDaily by remember { mutableStateOf(false) }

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
        // Attendance Hari Ini Recap
        AttendancePanel(warm = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("REKAP HARIAN", color = AttendanceColors.Gold, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 11.sp)
                    OutlinedButton(onClick = {
                        onRefresh()
                        loadSummary()
                        loadDaily(selectedDate)
                    }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                        AttendanceIcon(AttendanceGlyph.Refresh, Modifier.size(14.dp), AttendanceColors.Navy)
                        Spacer(Modifier.width(4.dp))
                        Text("Refresh", fontSize = 11.sp)
                    }
                }
                Text("Rekapitulasi Kehadiran Hari Ini", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)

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

                TextButton(onClick = onOpenAntrean, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Periksa status sinkronisasi antrean >", fontSize = 12.sp, color = AttendanceColors.Teal)
                }
            }
        }

        // Riwayat Kehadiran Harian per Tanggal (Filter DD-MM-YYYY, 1 Baris Tanggal + Previous / Next)
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("INFORMASI KEHADIRAN HARIAN", color = AttendanceColors.Gold, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, fontSize = 11.sp)
                    if (selectedDate != LocalDate.now()) {
                        TextButton(
                            onClick = { selectedDate = LocalDate.now() },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Hari Ini", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Teal)
                        }
                    }
                }
                Text("Pencarian Riwayat Kehadiran per Tanggal", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)

                // 1 Baris Input Filter Tanggal (DD-MM-YYYY dengan Pick Date)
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

                // Baris Navigasi: Previous & Next (Tanggal Mundur / Tanggal Maju)
                val canAdvance = selectedDate.isBefore(LocalDate.now())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { selectedDate = selectedDate.minusDays(1) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(40.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("‹ Hari Sebelumnya", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Navy)
                    }
                    OutlinedButton(
                        onClick = {
                            if (canAdvance) {
                                selectedDate = selectedDate.plusDays(1)
                            }
                        },
                        enabled = canAdvance,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).height(40.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            "Hari Berikutnya ›",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (canAdvance) AttendanceColors.Navy else AttendanceColors.Muted.copy(alpha = 0.4f)
                        )
                    }
                }

                // Tampilan 1 Baris / Card Riwayat Kehadiran pada Tanggal Tersebut
                if (isLoadingDaily) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = AttendanceColors.Navy, modifier = Modifier.size(24.dp))
                    }
                } else {
                    val rec = dailyRecord
                    val dateTitle = runCatching {
                        selectedDate.format(dayNameFormatter)
                    }.getOrDefault(selectedDate.format(dateFormatter))

                    val (statusText, statusBg, statusFg) = when (rec?.status) {
                        "COMPLETED" -> Triple("Hadir Lengkap ✓", Color(0xFFE6F4EA), Color(0xFF137333))
                        "ON_DUTY" -> Triple("Sedang Bertugas", Color(0xFFE0F2FE), Color(0xFF0369A1))
                        "INCOMPLETE" -> Triple("Tidak Check-out", Color(0xFFFEF3C7), Color(0xFF92400E))
                        "LEAVE" -> Triple("Izin / Cuti", Color(0xFFEDE9FE), Color(0xFF6D28D9))
                        "OFF_DAY" -> Triple("Hari Libur (Off)", Color(0xFFF1F5F9), Color(0xFF475569))
                        "UPCOMING" -> Triple("Jadwal Mendatang", Color(0xFFEFF6FF), Color(0xFF1D4ED8))
                        "NOT_YET" -> Triple("Belum Presensi", Color(0xFFFEF3C7), Color(0xFFB45309))
                        else -> Triple("Tidak Ada Catatan", Color(0xFFFEE2E2), Color(0xFFB91C1C))
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(dateTitle, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = AttendanceColors.Navy)
                                Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                                    Text(statusText, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = statusFg)
                                }
                            }

                            HorizontalDivider(color = Color(0xFFE2E8F0), thickness = 0.5.dp)

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text("Jam Masuk", fontSize = 10.5.sp, color = AttendanceColors.Muted)
                                    Text(rec?.checkinTime ?: "—", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                        color = if (rec?.checkinTime != null) Color(0xFF047857) else AttendanceColors.Muted)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text("Jam Pulang", fontSize = 10.5.sp, color = AttendanceColors.Muted)
                                    Text(rec?.checkoutTime ?: "—", fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                        color = if (rec?.checkoutTime != null) AttendanceColors.Navy else AttendanceColors.Muted)
                                }
                            }

                            if (rec?.shiftName != null || rec?.siteName != null) {
                                Text(
                                    "${rec.shiftName ?: "Shift Normal"}${if (!rec.shiftStart.isNullOrBlank()) " (${rec.shiftStart} - ${rec.shiftEnd})" else ""} • ${rec.siteName ?: "Head Office"}",
                                    fontSize = 11.sp,
                                    color = AttendanceColors.Muted
                                )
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
            }
        }

        // Statistik Bulanan
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Statistik Kehadiran Bulan Ini", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                    if (summary?.period != null) {
                        Text(summary?.period.orEmpty(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = AttendanceColors.Teal)
                    }
                }

                if (isLoadingSummary && summary == null) {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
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
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/* 8. HALAMAN NOTIFIKASI (Pusat Pemberitahuan)                               */
/* -------------------------------------------------------------------------- */
@Composable
internal fun NotifikasiPage(accountReference: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }

    var activeTab by remember { mutableStateOf("notifications") } // "notifications" | "announcements"
    var filterUnreadOnly by remember { mutableStateOf(false) }

    var notifications by remember { mutableStateOf<List<AttendanceNotificationItem>?>(null) }
    var announcements by remember { mutableStateOf<List<AttendanceAnnouncementItem>?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    fun loadData() {
        scope.launch {
            isLoading = true
            errorMessage = null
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
            isLoading = false
            when {
                notifResult is MobileResult.Success && annResult is MobileResult.Success -> {
                    notifications = notifResult.value
                    announcements = annResult.value
                    errorMessage = null
                }
                notifResult is MobileResult.Success -> {
                    notifications = notifResult.value
                    if (annResult is MobileResult.Failure) {
                        announcements = emptyList()
                    }
                }
                annResult is MobileResult.Success -> {
                    announcements = annResult.value
                    if (notifResult is MobileResult.Failure) {
                        notifications = emptyList()
                        errorMessage = notifResult.error.message
                    }
                }
                else -> {
                    val err = (notifResult as? MobileResult.Failure)?.error?.message
                        ?: (annResult as? MobileResult.Failure)?.error?.message
                        ?: "Gagal memuat notifikasi."
                    errorMessage = err
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        loadData()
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
        if (activeTab == "notifications") {
            notifications = notifications?.map { it.copy(isRead = true) }
            scope.launch {
                feedbackMessage = "Menandai semua notifikasi telah dibaca..."
                val res = withContext(Dispatchers.IO) {
                    runtime.auth.authorized(accountReference) {
                        runtime.api.ackAllNotifications(it.accessToken, it.deviceSessionId)
                    }
                }
                feedbackMessage = if (res is MobileResult.Success) {
                    "Semua notifikasi ditandai telah dibaca."
                } else {
                    "Gagal memperbarui status ke server."
                }
                delay(3000)
                feedbackMessage = null
            }
        } else {
            val unread = announcements?.filter { !it.isRead }.orEmpty()
            announcements = announcements?.map { it.copy(isRead = true) }
            scope.launch {
                feedbackMessage = "Menandai semua pengumuman telah dibaca..."
                withContext(Dispatchers.IO) {
                    unread.forEach { ann ->
                        runtime.auth.authorized(accountReference) {
                            runtime.api.ackAnnouncement(it.accessToken, it.deviceSessionId, ann.id)
                        }
                    }
                }
                feedbackMessage = "Semua pengumuman ditandai telah dibaca."
                delay(3000)
                feedbackMessage = null
            }
        }
    }

    val unreadNotifCount = notifications?.count { !it.isRead } ?: 0
    val unreadAnnCount = announcements?.count { !it.isRead } ?: 0

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header & Refresh Button
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Pusat Pemberitahuan",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 17.sp,
                    color = AttendanceColors.Navy,
                )
                Text(
                    text = "Notifikasi akun dan pengumuman resmi perusahaan",
                    fontSize = 11.5.sp,
                    color = AttendanceColors.Muted,
                )
            }
            Surface(
                shape = CircleShape,
                color = Color(0xFFF1F5F9),
                border = BorderStroke(0.5.dp, Color(0xFFCBD5E1)),
                modifier = Modifier.size(36.dp).clickable { loadData() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AttendanceIcon(AttendanceGlyph.Refresh, Modifier.size(16.dp), AttendanceColors.Navy)
                }
            }
        }

        // Sub-Tab Switch (Pemberitahuan vs Pengumuman)
        Row(
            modifier = Modifier.fillMaxWidth().background(Color(0xFFF1F5F9), RoundedCornerShape(12.dp)).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Tab Pemberitahuan
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (activeTab == "notifications") AttendanceColors.Navy else Color.Transparent,
                modifier = Modifier.weight(1f).clickable { activeTab = "notifications" }
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pemberitahuan",
                        fontWeight = if (activeTab == "notifications") FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = if (activeTab == "notifications") Color.White else AttendanceColors.Navy
                    )
                    if (unreadNotifCount > 0) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (activeTab == "notifications") AttendanceColors.Teal else Color(0xFFEF4444),
                        ) {
                            Text(
                                text = unreadNotifCount.toString(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }

            // Tab Pengumuman
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (activeTab == "announcements") AttendanceColors.Navy else Color.Transparent,
                modifier = Modifier.weight(1f).clickable { activeTab = "announcements" }
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pengumuman",
                        fontWeight = if (activeTab == "announcements") FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.5.sp,
                        color = if (activeTab == "announcements") Color.White else AttendanceColors.Navy
                    )
                    if (unreadAnnCount > 0) {
                        Spacer(Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (activeTab == "announcements") AttendanceColors.Teal else Color(0xFFEF4444),
                        ) {
                            Text(
                                text = unreadAnnCount.toString(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        // Filter Bar & Action Row
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Chip Semua
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (!filterUnreadOnly) Color(0xFFE2E8F0) else Color.Transparent,
                    border = BorderStroke(0.5.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier.clickable { filterUnreadOnly = false }
                ) {
                    Text(
                        text = "Semua",
                        fontSize = 11.sp,
                        fontWeight = if (!filterUnreadOnly) FontWeight.Bold else FontWeight.Normal,
                        color = AttendanceColors.Navy,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                // Chip Belum Dibaca
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (filterUnreadOnly) Color(0xFFE2E8F0) else Color.Transparent,
                    border = BorderStroke(0.5.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier.clickable { filterUnreadOnly = true }
                ) {
                    Text(
                        text = "Belum Dibaca",
                        fontSize = 11.sp,
                        fontWeight = if (filterUnreadOnly) FontWeight.Bold else FontWeight.Normal,
                        color = AttendanceColors.Navy,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            val currentUnread = if (activeTab == "notifications") unreadNotifCount else unreadAnnCount
            if (currentUnread > 0) {
                Text(
                    text = "Tandai Semua Dibaca",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AttendanceColors.Teal,
                    modifier = Modifier.clickable { markAllRead() }
                )
            }
        }

        // Feedback Banner
        if (feedbackMessage != null) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFE0F2FE),
                border = BorderStroke(1.dp, Color(0xFF7DD3FC)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = feedbackMessage.orEmpty(),
                    fontSize = 12.sp,
                    color = AttendanceColors.Navy,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Error Message
        if (errorMessage != null) {
            Notice(errorMessage.orEmpty(), true)
        }

        // Loading State
        if (isLoading && (notifications == null && announcements == null)) {
            Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AttendanceColors.Teal, modifier = Modifier.size(32.dp), strokeWidth = 2.5.dp)
            }
        } else if (activeTab == "notifications") {
            // NOTIFICATIONS LIST
            val list = notifications.orEmpty().filter { !filterUnreadOnly || !it.isRead }
            if (list.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AttendanceIcon(AttendanceGlyph.Bell, Modifier.size(32.dp), AttendanceColors.Muted)
                        Text(
                            text = if (filterUnreadOnly) "Tidak ada notifikasi yang belum dibaca" else "Belum ada notifikasi baru",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = AttendanceColors.Navy
                        )
                        Text(
                            text = "Semua pembaruan terkait permohonan izin, koreksi, dan profil akun akan tampil di sini.",
                            fontSize = 11.5.sp,
                            color = AttendanceColors.Muted,
                            textAlign = TextAlign.Center
                        )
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
                        border = if (!item.isRead) BorderStroke(1.5.dp, AttendanceColors.Teal.copy(alpha = 0.6f))
                                 else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth().clickable { markNotifRead(item) }
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                                        Text(
                                            text = item.type.uppercase(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (!item.isRead) {
                                        Surface(shape = CircleShape, color = AttendanceColors.Teal) {
                                            Text(
                                                text = "BARU",
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = formatIndoDateTime(item.createdAt),
                                    fontSize = 10.sp,
                                    color = AttendanceColors.Muted
                                )
                            }
                            Text(
                                text = item.title,
                                fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = AttendanceColors.Navy
                            )
                            Text(
                                text = item.message,
                                fontSize = 11.5.sp,
                                color = if (!item.isRead) AttendanceColors.Navy.copy(alpha = 0.85f) else AttendanceColors.Muted,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        } else {
            // ANNOUNCEMENTS LIST
            val list = announcements.orEmpty().filter { !filterUnreadOnly || !it.isRead }
            if (list.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AttendanceIcon(AttendanceGlyph.Document, Modifier.size(32.dp), AttendanceColors.Muted)
                        Text(
                            text = if (filterUnreadOnly) "Tidak ada pengumuman yang belum dibaca" else "Belum ada pengumuman baru",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = AttendanceColors.Navy
                        )
                        Text(
                            text = "Pengumuman resmi dari manajemen unit dan perusahaan akan tampil di sini.",
                            fontSize = 11.5.sp,
                            color = AttendanceColors.Muted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                list.forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (!item.isRead) Color(0xFFFAFDFF) else Color.White,
                        border = if (!item.isRead) BorderStroke(1.5.dp, AttendanceColors.Teal.copy(alpha = 0.6f))
                                 else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth().clickable { markAnnRead(item) }
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0E7FF)) {
                                        Text(
                                            text = item.targetType.uppercase(),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF3730A3),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    if (item.isMandatory) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFFEE2E2)) {
                                            Text(
                                                text = "PENTING",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFDC2626),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    if (!item.isRead) {
                                        Surface(shape = CircleShape, color = AttendanceColors.Teal) {
                                            Text(
                                                text = "BARU",
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = formatIndoDateTime(item.createdAt),
                                    fontSize = 10.sp,
                                    color = AttendanceColors.Muted
                                )
                            }
                            Text(
                                text = item.title,
                                fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = AttendanceColors.Navy
                            )
                            Text(
                                text = item.message,
                                fontSize = 11.5.sp,
                                color = if (!item.isRead) AttendanceColors.Navy.copy(alpha = 0.85f) else AttendanceColors.Muted,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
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

