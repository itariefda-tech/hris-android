package id.my.feira.app.hris.mobile.attendance

import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.util.UUID

private fun parsePatrolOpsTimeline(data: JSONObject): Pair<PatrolOpsSummary, List<PatrolOpsEventItem>> {
    val sObj = data.optJSONObject("summary")
    val summary = PatrolOpsSummary(
        total = sObj?.optInt("total", 0) ?: 0,
        open = sObj?.optInt("open", 0) ?: 0,
        gate = sObj?.optInt("gate", 0) ?: 0,
        incident = sObj?.optInt("incident", 0) ?: 0,
        criticalOpen = sObj?.optInt("critical_open", 0) ?: 0,
        evidence = (sObj?.optInt("photo_count", 0) ?: 0) +
            (sObj?.optInt("video_count", 0) ?: 0) +
            (sObj?.optInt("document_count", 0) ?: 0),
    )
    val arr = data.optJSONArray("items") ?: JSONArray()
    val items = (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        PatrolOpsEventItem(
            id = obj.optLong("id"),
            category = obj.optString("category", "activity"),
            eventType = obj.optString("event_type", ""),
            severity = obj.optString("severity", ""),
            status = obj.optString("status", "open"),
            siteName = obj.optString("site_name", "Site aktif").ifBlank { "Site aktif" },
            note = obj.optString("note", "").ifBlank { obj.optString("event_type", "Tidak ada keterangan") },
            createdAt = obj.optString("created_at", "-"),
            isEmergency = obj.optBoolean("is_emergency", false) || obj.optInt("is_emergency", 0) == 1,
            hasPhoto = obj.optString("photo_path").let { it.isNotBlank() && it != "null" },
            hasGps = obj.has("lat") && !obj.isNull("lat") && obj.has("lng") && !obj.isNull("lng"),
        )
    }
    return summary to items
}

private fun categoryTitle(cat: String): String = when (cat.lowercase()) {
    "incident" -> "Insiden"
    "gate" -> "Gate Log"
    "handover" -> "Handover"
    "activity" -> "Catatan Patroli"
    else -> "Patroli Ops"
}

@Composable
internal fun PatrolOpsPage(
    accountReference: String,
    today: AttendanceTodayContext? = null,
    gpsLat: Double? = null,
    gpsLng: Double? = null,
    gpsAccuracy: Float? = null,
    onRequestGps: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }

    var activeMode by remember { mutableStateOf("incident") } // incident | evidence | activity | gate | handover
    var summary by remember(accountReference) { mutableStateOf(PatrolOpsSummary()) }
    var timeline by remember(accountReference) { mutableStateOf<List<PatrolOpsEventItem>?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackErr by remember { mutableStateOf(false) }

    // Incident
    var incType by remember { mutableStateOf("security") }
    var incSeverity by remember { mutableStateOf("warning") }
    var incLocation by remember { mutableStateOf("") }
    var incEmergency by remember { mutableStateOf(false) }
    var incNote by remember { mutableStateOf("") }

    // Activity / Ronde & Evidence
    var patrolArea by remember { mutableStateOf("") }
    var activityNote by remember { mutableStateOf("") }
    var attachmentBase64 by remember { mutableStateOf<String?>(null) }
    var attachmentName by remember { mutableStateOf<String?>(null) }

    // Gate
    var gateType by remember { mutableStateOf("visitor") }
    var gateDirection by remember { mutableStateOf("in") }
    var visitorName by remember { mutableStateOf("") }
    var vehiclePlate by remember { mutableStateOf("") }
    var vehicleType by remember { mutableStateOf("") }
    var gateNote by remember { mutableStateOf("") }

    // Handover
    var areaCondition by remember { mutableStateOf("") }
    var pendingIssue by remember { mutableStateOf("") }
    var checkHt by remember { mutableStateOf(false) }
    var checkFlashlight by remember { mutableStateOf(false) }
    var checkKeys by remember { mutableStateOf(false) }
    var handoverNote by remember { mutableStateOf("") }

    // Emergency SOS Demo Theater (local only, never submits to server)
    var sosDemoOpen by remember { mutableStateOf(false) }
    var sosDemoStep by remember { mutableIntStateOf(1) }

    LaunchedEffect(sosDemoOpen) {
        if (!sosDemoOpen) return@LaunchedEffect
        sosDemoStep = 1
        delay(950)
        sosDemoStep = 2
        delay(1150)
        sosDemoStep = 3
        delay(1300)
        sosDemoStep = 4
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            while (out.size() <= 10 * 1024 * 1024) {
                                val read = input.read(buf)
                                if (read < 0) break
                                out.write(buf, 0, read)
                            }
                            out.toByteArray()
                        } ?: error("File gagal dibaca.")
                        require(bytes.size <= 10 * 1024 * 1024) { "Maksimal ukuran file 10 MB." }
                        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                        val ext = when {
                            mime.contains("png") -> "png"
                            mime.contains("pdf") -> "pdf"
                            mime.contains("mp4") -> "mp4"
                            else -> "jpg"
                        }
                        "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP) to "evidence_${System.currentTimeMillis()}.$ext"
                    }
                }
                loaded.onSuccess { (b64, name) ->
                    attachmentBase64 = b64
                    attachmentName = name
                    feedback = "Evidence siap dikirim: $name"
                    feedbackErr = false
                }.onFailure { err ->
                    feedback = err.message ?: "Gagal membaca file."
                    feedbackErr = true
                }
            }
        }
    }

    fun loadTimeline() {
        if (isLoading) return
        isLoading = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.employeeRequest("GET", "/patrol-ops/timeline", null, it.accessToken, it.deviceSessionId)
                }
            }
            isLoading = false
            when (res) {
                is MobileResult.Success -> {
                    val (sum, items) = parsePatrolOpsTimeline(res.value)
                    summary = sum
                    timeline = items
                }
                is MobileResult.Failure -> {
                    if (timeline == null) timeline = emptyList()
                    feedback = res.error.message
                    feedbackErr = true
                }
            }
        }
    }

    LaunchedEffect(accountReference) {
        loadTimeline()
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Hero KPI Card
        AttendancePanel(warm = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PATROLI OPERASIONAL", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = AttendanceColors.Teal, letterSpacing = 0.8.sp)
                        Text("Patroli Ops", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = AttendanceColors.Navy)
                        Text(today?.site?.name ?: "Catat insiden, evidence, ronde, gate, & handover.", fontSize = 12.sp, color = AttendanceColors.Muted)
                    }
                    OutlinedButton(onClick = { loadTimeline() }, enabled = !isLoading, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(if (isLoading) "Muat..." else "Refresh", fontSize = 11.5.sp)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PatrolKpiChip("Total", summary.total, AttendanceColors.Blue, Modifier.weight(1f))
                    PatrolKpiChip("Open", summary.open, Color(0xFFD97706), Modifier.weight(1f))
                    PatrolKpiChip("Gate", summary.gate, AttendanceColors.Teal, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PatrolKpiChip("Insiden", summary.incident, Color(0xFFDC2626), Modifier.weight(1f))
                    PatrolKpiChip("Critical", summary.criticalOpen, Color(0xFF7C3AED), Modifier.weight(1f))
                    PatrolKpiChip("Evidence", summary.evidence, Color(0xFF059669), Modifier.weight(1f))
                }
            }
        }

        // Emergency SOS Dispatch & Demo Card
        PatrolEmergencySosCard(
            demoOpen = sosDemoOpen,
            demoStep = sosDemoStep,
            onRealSos = {
                activeMode = "incident"
                incType = "emergency"
                incSeverity = "critical"
                incEmergency = true
                feedback = "Mode SOS aktif: lengkapi lokasi & deskripsi untuk mengirim eskalasi."
                feedbackErr = false
            },
            onStartDemo = { sosDemoOpen = true },
            onCloseDemo = { sosDemoOpen = false; sosDemoStep = 1 },
        )

        // Form Card with 5 DSBEV1 Tabs
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val modes = listOf(
                    "incident" to "Insiden",
                    "evidence" to "Evidence",
                    "activity" to "Catat Ronde",
                    "gate" to "Gate",
                    "handover" to "Handover",
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    modes.forEach { (key, label) ->
                        val active = activeMode == key
                        Surface(
                            onClick = { activeMode = key; feedback = null },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) AttendanceColors.Teal else Color.White,
                            border = BorderStroke(1.dp, if (active) AttendanceColors.Teal else Color(0xFFCBD5E1)),
                        ) {
                            Text(
                                label,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color.White else AttendanceColors.Navy,
                            )
                        }
                    }
                }

                when (activeMode) {
                    "incident" -> {
                        Text("Jenis Insiden", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("security" to "Keamanan", "hazard" to "Hazard", "medical" to "Medis", "fire" to "Kebakaran", "emergency" to "Emergency").forEach { (k, lbl) ->
                                val active = incType == k
                                Surface(
                                    onClick = { incType = k },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (active) AttendanceColors.Navy else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (active) AttendanceColors.Navy else Color(0xFFCBD5E1)),
                                ) {
                                    Text(
                                        lbl,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else AttendanceColors.Navy,
                                    )
                                }
                            }
                        }
                        Text("Severity", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("warning" to "Warning", "high" to "High", "critical" to "Critical").forEach { (k, lbl) ->
                                val active = incSeverity == k
                                Surface(
                                    onClick = { incSeverity = k },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) Color(0xFFE2E8F0) else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (active) Color(0xFF94A3B8) else Color(0xFFCBD5E1)),
                                ) {
                                    Text(
                                        lbl,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) AttendanceColors.Navy else AttendanceColors.Muted,
                                    )
                                }
                            }
                        }
                        OutlinedTextField(incLocation, { if (it.length <= 240) incLocation = it }, label = { Text("Lokasi / Post") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(incEmergency, { incEmergency = it; if (it) incSeverity = "critical" })
                            Text("Tandai Emergency & eskalasi segera", fontSize = 12.sp, color = Color(0xFFDC2626), fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedTextField(incNote, { if (it.length <= 2000) incNote = it }, label = { Text("Deskripsi insiden & tindakan awal") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
                    }
                    "evidence" -> {
                        Text("Lampirkan foto, video, atau PDF aktivitas shift.", fontSize = 12.sp, color = AttendanceColors.Muted)
                        OutlinedTextField(activityNote, { if (it.length <= 2000) activityNote = it }, label = { Text("Keterangan evidence") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                        OutlinedButton(
                            onClick = { filePicker.launch(arrayOf("image/*", "application/pdf", "video/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color(0xFFF1F5F9),
                                contentColor = AttendanceColors.Navy,
                            ),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        ) {
                            Text(attachmentName?.let { "File: $it (Ganti)" } ?: "Pilih File Evidence (maks. 10 MB)", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    "activity" -> {
                        OutlinedTextField(patrolArea, { if (it.length <= 160) patrolArea = it }, label = { Text("Area / Post") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(activityNote, { if (it.length <= 2000) activityNote = it }, label = { Text("Hasil observasi (kondisi pintu, lampu, keamanan)") }, minLines = 3, maxLines = 5, modifier = Modifier.fillMaxWidth())
                        OutlinedButton(
                            onClick = { filePicker.launch(arrayOf("image/*", "application/pdf")) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color(0xFFF1F5F9),
                                contentColor = AttendanceColors.Navy,
                            ),
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        ) {
                            Text(attachmentName?.let { "Lampiran: $it" } ?: "Tambah Foto / Dokumen (Opsional)", fontWeight = FontWeight.SemiBold)
                        }
                    }
                    "gate" -> {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("visitor" to "Visitor", "vehicle" to "Kendaraan", "goods" to "Barang").forEach { (k, lbl) ->
                                val active = gateType == k
                                Surface(
                                    onClick = { gateType = k },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (active) AttendanceColors.Navy else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (active) AttendanceColors.Navy else Color(0xFFCBD5E1)),
                                ) {
                                    Text(
                                        lbl,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else AttendanceColors.Navy,
                                    )
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("in" to "Masuk (IN)", "out" to "Keluar (OUT)").forEach { (k, lbl) ->
                                val active = gateDirection == k
                                Surface(
                                    onClick = { gateDirection = k },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (active) Color(0xFFE2E8F0) else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (active) Color(0xFF94A3B8) else Color(0xFFCBD5E1)),
                                ) {
                                    Text(
                                        lbl,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        fontSize = 11.5.sp,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        color = if (active) AttendanceColors.Navy else AttendanceColors.Muted,
                                    )
                                }
                            }
                        }
                        OutlinedTextField(visitorName, { if (it.length <= 160) visitorName = it }, label = { Text("Nama Visitor / Driver") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(vehiclePlate, { if (it.length <= 24) vehiclePlate = it }, label = { Text("Plat Nomor") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(vehicleType, { if (it.length <= 80) vehicleType = it }, label = { Text("Jenis Kendaraan") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(gateNote, { if (it.length <= 1000) gateNote = it }, label = { Text("Catatan") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                    "handover" -> {
                        OutlinedTextField(areaCondition, { if (it.length <= 240) areaCondition = it }, label = { Text("Kondisi Area") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(pendingIssue, { if (it.length <= 240) pendingIssue = it }, label = { Text("Pending Issue") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text("Kesiapan Peralatan", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checkHt, { checkHt = it }); Text("HT / Radio Ready", fontSize = 12.sp) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checkFlashlight, { checkFlashlight = it }); Text("Senter Ready", fontSize = 12.sp) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(checkKeys, { checkKeys = it }); Text("Kunci / Access Card Ready", fontSize = 12.sp) }
                        OutlinedTextField(handoverNote, { if (it.length <= 2000) handoverNote = it }, label = { Text("Catatan Handover") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    }
                }

                feedback?.let { msg ->
                    Text(msg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (feedbackErr) Color(0xFFDC2626) else Color(0xFF059669))
                }

                Button(
                    enabled = !isSubmitting,
                    onClick = {
                        val body = JSONObject()
                            .put("client_request_id", "mob-patrol-${UUID.randomUUID()}")
                            .put("device_time", Instant.now().toString())
                        when (activeMode) {
                            "incident" -> {
                                if (incLocation.trim().isBlank() || incNote.trim().isBlank()) {
                                    feedback = "Lokasi dan deskripsi insiden wajib diisi."; feedbackErr = true; return@Button
                                }
                                body.put("category", "incident")
                                    .put("event_type", incType)
                                    .put("severity", if (incEmergency) "critical" else incSeverity)
                                    .put("location", incLocation.trim())
                                    .put("note", incNote.trim())
                                if (incEmergency) body.put("is_emergency", true)
                                if (gpsLat != null && gpsLng != null) {
                                    body.put("lat", gpsLat).put("lng", gpsLng).put("gps_accuracy", gpsAccuracy?.toInt() ?: 0)
                                } else {
                                    onRequestGps()
                                    body.put("gps_unavailable_reason", "gps_unavailable")
                                }
                            }
                            "evidence" -> {
                                if (attachmentBase64 == null) {
                                    feedback = "Pilih file evidence terlebih dahulu."; feedbackErr = true; return@Button
                                }
                                body.put("category", "activity")
                                    .put("event_type", "evidence")
                                    .put("note", activityNote.trim().ifBlank { "Evidence operasional" })
                                    .put("photo_base64", attachmentBase64)
                                    .put("photo_filename", attachmentName ?: "evidence.jpg")
                            }
                            "activity" -> {
                                if (activityNote.trim().isBlank()) {
                                    feedback = "Hasil observasi wajib diisi."; feedbackErr = true; return@Button
                                }
                                body.put("category", "activity")
                                    .put("event_type", "routine_patrol")
                                    .put("patrol_area", patrolArea.trim())
                                    .put("note", activityNote.trim())
                                attachmentBase64?.let {
                                    body.put("photo_base64", it).put("photo_filename", attachmentName ?: "ronde.jpg")
                                }
                            }
                            "gate" -> {
                                val plate = vehiclePlate.trim()
                                val visitor = visitorName.trim()
                                if (plate.isBlank() && !(gateType in setOf("visitor", "goods") && visitor.isNotBlank())) {
                                    feedback = "Isi plat nomor, atau isi nama visitor/driver."; feedbackErr = true; return@Button
                                }
                                body.put("category", "gate")
                                    .put("event_type", gateType)
                                    .put("direction", gateDirection)
                                    .put("visitor_name", visitor)
                                    .put("vehicle_plate", plate)
                                    .put("vehicle_type", vehicleType.trim())
                                    .put("note", gateNote.trim())
                            }
                            "handover" -> {
                                val checklist = JSONArray().apply {
                                    if (checkHt) put("HT: Ready")
                                    if (checkFlashlight) put("Senter: Ready")
                                    if (checkKeys) put("Kunci: Ready")
                                }
                                if (checklist.length() == 0 && areaCondition.isBlank() && pendingIssue.isBlank() && handoverNote.isBlank()) {
                                    feedback = "Lengkapi checklist, kondisi area, pending issue, atau catatan handover."; feedbackErr = true; return@Button
                                }
                                body.put("category", "handover")
                                    .put("event_type", "handover")
                                    .put("area_condition", areaCondition.trim())
                                    .put("pending_issue", pendingIssue.trim())
                                    .put("checklist", checklist)
                                    .put("note", handoverNote.trim())
                            }
                        }

                        isSubmitting = true
                        feedback = null
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                runtime.auth.authorized(accountReference) {
                                    runtime.api.employeeRequest("POST", "/patrol-ops/create", body, it.accessToken, it.deviceSessionId)
                                }
                            }
                            isSubmitting = false
                            when (res) {
                                is MobileResult.Success -> {
                                    incLocation = ""; incNote = ""; incEmergency = false
                                    patrolArea = ""; activityNote = ""; attachmentBase64 = null; attachmentName = null
                                    visitorName = ""; vehiclePlate = ""; vehicleType = ""; gateNote = ""
                                    areaCondition = ""; pendingIssue = ""; handoverNote = ""
                                    checkHt = false; checkFlashlight = false; checkKeys = false
                                    feedback = res.value.optString("message", "Aktivitas patroli tersimpan.")
                                    feedbackErr = false
                                    loadTimeline()
                                }
                                is MobileResult.Failure -> {
                                    feedback = res.error.message
                                    feedbackErr = true
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                ) {
                    Text(if (isSubmitting) "Menyimpan..." else "Simpan ke Patroli Ops", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Shift Timeline Card
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Timeline Shift Hari Ini", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                val items = timeline
                if (items == null) {
                    Text("Memuat timeline...", fontSize = 12.sp, color = AttendanceColors.Muted)
                } else if (items.isEmpty()) {
                    Text("Belum ada log patroli untuk hari ini.", fontSize = 12.sp, color = AttendanceColors.Muted)
                } else {
                    items.take(30).forEach { ev ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, if (ev.isEmergency) Color(0xFFEF4444) else Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${categoryTitle(ev.category)} · ${ev.status.uppercase()}", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = AttendanceColors.Navy)
                                    Text(ev.createdAt.takeLast(8), fontSize = 10.5.sp, color = AttendanceColors.Muted)
                                }
                                Text(ev.note, fontSize = 12.sp, color = AttendanceColors.Navy)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (ev.isEmergency) PatrolBadge("EMERGENCY", Color(0xFFDC2626))
                                    if (ev.severity.isNotBlank() && ev.category == "incident") PatrolBadge(ev.severity.uppercase(), Color(0xFFD97706))
                                    if (ev.hasPhoto) PatrolBadge("Evidence", AttendanceColors.Blue)
                                    if (ev.hasGps) PatrolBadge("GPS", Color(0xFF059669))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PatrolKpiChip(label: String, count: Int, accent: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = accent.copy(alpha = 0.08f), border = BorderStroke(1.dp, accent.copy(alpha = 0.25f))) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontSize = 10.sp, color = AttendanceColors.Muted, fontWeight = FontWeight.SemiBold)
            Text(count.toString(), fontSize = 16.sp, color = accent, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun PatrolBadge(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(6.dp), color = color.copy(alpha = 0.12f)) {
        Text(text, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun PatrolEmergencySosCard(
    demoOpen: Boolean,
    demoStep: Int,
    onRealSos: () -> Unit,
    onStartDemo: () -> Unit,
    onCloseDemo: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "patrolSosPulse")
    val pulseFrac by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(animation = tween(1600, easing = LinearEasing), repeatMode = RepeatMode.Restart),
        label = "patrolSosFrac",
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFFFFF5F5),
        border = BorderStroke(1.dp, Color(0x66EF4444)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text("RESPON DARURAT & OPERASIONAL", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB91C1C), letterSpacing = 0.8.sp)
                    Text("Tombol Emergency (SOS)", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = AttendanceColors.Navy)
                    Text("Picu eskalasi cepat ke Danru / rekan jaga atau uji simulasi respon.", fontSize = 11.5.sp, color = AttendanceColors.Muted)
                }
                Spacer(Modifier.width(8.dp))
                PatrolBadge("Danru / Rekan Siaga", Color(0xFFDC2626))
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRealSos,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626), contentColor = Color.White),
                ) {
                    Text("SOS", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                }
                OutlinedButton(
                    onClick = onStartDemo,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = AttendanceColors.Navy),
                ) {
                    Text("Simulasi Emergency", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                }
            }

            if (demoOpen) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0x66EF4444)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(999.dp), color = Color(0x26F59E0B)) {
                                Text("Mode Simulasi Demo (Tidak tersimpan)", Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                            }
                            OutlinedButton(onClick = onCloseDemo, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.height(30.dp)) {
                                Text("Tutup", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                            }
                        }

                        // Dark Dispatch Radar
                        Box(
                            modifier = Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF0B1524)),
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val sosPt = Offset(w * 0.28f, h * 0.56f)
                                val posPt = Offset(w * 0.76f, h * 0.34f)
                                drawLine(
                                    color = Color(0xFFEF4444),
                                    start = sosPt,
                                    end = posPt,
                                    strokeWidth = 2.4f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), phase = -(pulseFrac * 36f)),
                                )
                                drawCircle(Color(0xFFEF4444).copy(alpha = 0.65f * (1f - pulseFrac)), radius = 18.dp.toPx() + 18.dp.toPx() * pulseFrac, center = sosPt)
                                drawCircle(Color(0xFFEF4444), radius = 16.dp.toPx(), center = sosPt, style = Stroke(width = 2f))
                                drawCircle(Color(0xFFDC2626), radius = 7.dp.toPx(), center = sosPt)
                                drawCircle(Color.White, radius = 7.dp.toPx(), center = sosPt, style = Stroke(width = 2f))

                                drawRoundRect(Color(0xFF0F2947), Offset(posPt.x - 28.dp.toPx(), posPt.y - 11.dp.toPx()), Size(56.dp.toPx(), 22.dp.toPx()), CornerRadius(5.dp.toPx(), 5.dp.toPx()))
                                val frac = when (demoStep) {
                                    1 -> 0f
                                    2 -> 0.33f
                                    3 -> 0.68f
                                    else -> 0.9f
                                }
                                val respPt = Offset(posPt.x + (sosPt.x - posPt.x) * frac, posPt.y + (sosPt.y - posPt.y) * frac)
                                drawCircle(Color(0xFF0284C7), radius = 8.dp.toPx(), center = respPt)
                                drawCircle(Color.White, radius = 8.dp.toPx(), center = respPt, style = Stroke(width = 2f))
                            }
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0xD90F172A), modifier = Modifier.align(Alignment.TopStart).padding(7.dp)) {
                                Text("-6.21378, 106.81891 · ±4m", Modifier.padding(horizontal = 7.dp, vertical = 3.dp), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE2E8F0))
                            }
                            Surface(shape = RoundedCornerShape(6.dp), color = Color(0xD90F172A), border = BorderStroke(1.dp, Color(0x88EF4444)), modifier = Modifier.align(Alignment.TopEnd).padding(7.dp)) {
                                val etaText = if (demoStep >= 4) "Back-up Tiba · Respon 42s" else "Back-up Tiba: 00:${(58 - demoStep * 14).coerceAtLeast(12)}"
                                Text(etaText, Modifier.padding(horizontal = 7.dp, vertical = 3.dp), fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFCA5A5))
                            }
                        }

                        val steps = listOf(
                            1 to ("GPS Terkunci (±4m)" to "Koordinat & titik pos otomatis terikat anti-manipulasi"),
                            2 to ("Alert Danru / Rekan Terkirim" to "Notifikasi insiden & room koordinasi langsung terbuka"),
                            3 to ("Back-up Menuju Lokasi" to "Danru atau rekan terdekat menerima rute tujuan"),
                            4 to ("Audit & Bukti Siap" to "Log Critical + foto/video tercatat di Timeline Shift"),
                        )
                        steps.forEach { (idx, pair) ->
                            val (title, sub) = pair
                            val done = idx < demoStep
                            val active = idx == demoStep
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, when {
                                    active -> Color(0xFFEF4444)
                                    done -> Color(0x8810B981)
                                    else -> Color(0xFFE2E8F0)
                                }),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.padding(9.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier.size(20.dp).clip(CircleShape).background(when {
                                            done -> Color(0xFF059669)
                                            active -> Color(0xFFDC2626)
                                            else -> Color(0xFFE2E8F0)
                                        }),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(if (done) "✓" else idx.toString(), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = if (done || active) Color.White else AttendanceColors.Navy)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text(title, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Navy)
                                        Text(sub, fontSize = 10.5.sp, color = AttendanceColors.Muted)
                                    }
                                }
                            }
                        }

                        if (demoStep >= 4) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFFF5F5),
                                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Insiden · Critical Escalation", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AttendanceColors.Navy)
                                    Text("Indikasi panas berlebih pada panel B1; pengamanan area dilakukan & Danru / rekan merespon ke titik.", fontSize = 11.sp, color = AttendanceColors.Navy)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        PatrolBadge("CRITICAL", Color(0xFFDC2626))
                                        PatrolBadge("EMERGENCY", Color(0xFFDC2626))
                                        PatrolBadge("Evidence", AttendanceColors.Blue)
                                        PatrolBadge("GPS ±4m", Color(0xFF059669))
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
