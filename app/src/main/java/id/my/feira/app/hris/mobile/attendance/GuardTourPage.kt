package id.my.feira.app.hris.mobile.attendance

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.zxing.integration.android.IntentIntegrator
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

private fun parseGuardTourStatus(data: JSONObject): GuardTourStatusState {
    val routesArr = data.optJSONArray("routes") ?: JSONArray()
    val routes = (0 until routesArr.length()).mapNotNull { i ->
        val obj = routesArr.optJSONObject(i) ?: return@mapNotNull null
        GuardTourRoute(
            id = obj.optLong("id"),
            name = obj.optString("name", "Route"),
            checkpointCount = obj.optInt("checkpoint_count", 0),
            scanMode = obj.optString("scan_mode", "qr"),
            roundsPerShift = obj.optInt("rounds_per_shift", 1),
            roundIntervalMinutes = obj.optInt("round_interval_minutes", 0),
            slaWindowMinutes = obj.optInt("sla_window_minutes", 0),
            requireGps = obj.optBoolean("require_gps", false) || obj.optInt("require_gps", 0) == 1,
            requireSelfie = obj.optBoolean("require_selfie", false) || obj.optInt("require_selfie", 0) == 1,
            strictMode = obj.optBoolean("strict_mode", false) || obj.optInt("strict_mode", 0) == 1,
        )
    }
    val routeObj = data.optJSONObject("route")
    val activeRoute = routeObj?.let { obj ->
        GuardTourRoute(
            id = obj.optLong("id"),
            name = obj.optString("name", "Route"),
            checkpointCount = obj.optInt("checkpoint_count", 0),
            scanMode = obj.optString("scan_mode", "qr"),
            roundsPerShift = obj.optInt("rounds_per_shift", 1),
            roundIntervalMinutes = obj.optInt("round_interval_minutes", 0),
            slaWindowMinutes = obj.optInt("sla_window_minutes", 0),
            requireGps = obj.optBoolean("require_gps", false) || obj.optInt("require_gps", 0) == 1,
            requireSelfie = obj.optBoolean("require_selfie", false) || obj.optInt("require_selfie", 0) == 1,
            strictMode = obj.optBoolean("strict_mode", false) || obj.optInt("strict_mode", 0) == 1,
        )
    } ?: routes.firstOrNull()

    val cpArr = data.optJSONArray("checkpoints") ?: JSONArray()
    val checkpoints = (0 until cpArr.length()).mapNotNull { i ->
        val obj = cpArr.optJSONObject(i) ?: return@mapNotNull null
        val checklistArr = obj.optJSONArray("checklist")
        val checklist = if (checklistArr != null) {
            (0 until checklistArr.length()).mapNotNull { idx ->
                val raw = checklistArr.opt(idx)
                when (raw) {
                    is JSONObject -> raw.optString("label").ifBlank { raw.optString("name") }.takeIf { it.isNotBlank() }
                    else -> raw?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                }
            }
        } else emptyList()
        GuardTourCheckpoint(
            id = obj.optLong("id"),
            sequenceNo = obj.optInt("sequence_no", i + 1),
            name = obj.optString("name", "Checkpoint"),
            status = obj.optString("status", "pending"),
            radiusMeters = obj.optInt("radius_meters", 15),
            latitude = obj.optDouble("latitude").takeIf { !it.isNaN() },
            longitude = obj.optDouble("longitude").takeIf { !it.isNaN() },
            scannedAt = obj.optString("scanned_at").takeIf { it.isNotBlank() && it != "null" },
            markerType = obj.optString("marker_type", "qr").ifBlank { "qr" },
            markerValue = obj.optString("marker_value", "").takeIf { it != "null" }.orEmpty(),
            markerReady = obj.optBoolean("marker_ready", false),
            checklist = checklist,
        )
    }
    val scanArr = data.optJSONArray("recent_scans") ?: JSONArray()
    val scans = (0 until scanArr.length()).mapNotNull { i ->
        val obj = scanArr.optJSONObject(i) ?: return@mapNotNull null
        GuardTourScanItem(
            checkpointSequence = obj.optInt("checkpoint_sequence", 0),
            checkpointName = obj.optString("checkpoint_name", "Checkpoint"),
            method = obj.optString("method", "qr"),
            validationStatus = obj.optString("validation_status", "-"),
            timestamp = obj.optString("timestamp", "-"),
            gpsDistanceM = obj.optDouble("gps_distance_m").takeIf { !it.isNaN() },
            note = obj.optString("note").takeIf { it.isNotBlank() && it != "null" },
        )
    }
    val histArr = data.optJSONArray("history") ?: JSONArray()
    val history = (0 until histArr.length()).mapNotNull { i ->
        val obj = histArr.optJSONObject(i) ?: return@mapNotNull null
        GuardTourHistoryItem(
            id = obj.optLong("id"),
            date = obj.optString("date", "-"),
            routeId = obj.optLong("route_id"),
            roundNo = obj.optInt("round_no", 1),
            status = obj.optString("status", "-"),
            completedCheckpoints = obj.optInt("completed_checkpoints", 0),
            totalCheckpoints = obj.optInt("total_checkpoints", 0),
        )
    }
    val progress = data.optJSONObject("progress")
    val rounds = data.optJSONObject("rounds")
    val allowed = data.optJSONObject("allowed")
    val tour = data.optJSONObject("tour")
    val scanProof = data.optJSONObject("scan_proof")
    return GuardTourStatusState(
        status = data.optString("status", "standby"),
        siteName = data.optString("site_name", ""),
        businessDate = data.optString("business_date", ""),
        checkinExists = data.optBoolean("checkin_exists", false),
        checkoutExists = data.optBoolean("checkout_exists", false),
        canStart = allowed?.optBoolean("can_start", false) ?: false,
        canScan = allowed?.optBoolean("can_scan", false) ?: false,
        scanProofValue = scanProof?.optString("value", "") ?: "",
        tourId = tour?.optLong("id")?.takeIf { it > 0 },
        tourStatus = tour?.optString("status")?.takeIf { it.isNotBlank() && it != "null" },
        tourStartedAt = tour?.optString("started_at")?.takeIf { it.isNotBlank() && it != "null" },
        tourDueAt = tour?.optString("due_at")?.takeIf { it.isNotBlank() && it != "null" },
        completedCount = progress?.optInt("completed", 0) ?: 0,
        totalCount = progress?.optInt("total", 0) ?: 0,
        percent = progress?.optInt("percent", 0) ?: 0,
        currentRound = rounds?.optInt("current", 0) ?: 0,
        nextRound = rounds?.optInt("next_round", 1) ?: 1,
        targetRounds = rounds?.optInt("target", 1) ?: 1,
        activeRoute = activeRoute,
        routes = routes,
        checkpoints = checkpoints,
        recentScans = scans,
        history = history,
    )
}

private fun parseSetupRequests(data: JSONObject): List<GuardTourSetupRequestItem> {
    val arr = data.optJSONArray("items") ?: JSONArray()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        GuardTourSetupRequestItem(
            id = obj.optLong("id"),
            status = obj.optString("status", "pending"),
            statusLabel = obj.optString("status_label", obj.optString("status", "pending")),
            actionLabel = obj.optString("action_label", obj.optString("setup_action", "Setup")),
            routeName = obj.optString("route_name", "-"),
            checkpointName = obj.optString("checkpoint_name", "-"),
            createdAt = obj.optString("created_at").takeIf { it.isNotBlank() && it != "null" },
            reviewedNote = obj.optString("reviewed_note").takeIf { it.isNotBlank() && it != "null" },
        )
    }
}

private fun Bitmap.toGuardTourBase64(): String {
    val out = ByteArrayOutputStream()
    compress(Bitmap.CompressFormat.JPEG, 80, out)
    return "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

@Composable
internal fun GuardTourPage(
    accountReference: String,
    today: AttendanceTodayContext? = null,
    canSetupRequest: Boolean = false,
    gpsLat: Double? = null,
    gpsLng: Double? = null,
    gpsAccuracy: Float? = null,
    onRequestGps: () -> Unit = {},
    officerName: String = "",
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }

    var state by remember(accountReference) { mutableStateOf<GuardTourStatusState?>(null) }
    var selectedRouteId by remember(accountReference) { mutableStateOf<Long?>(null) }
    var setupRequests by remember(accountReference) { mutableStateOf<List<GuardTourSetupRequestItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusError by remember { mutableStateOf(false) }
    var routeMenuOpen by remember { mutableStateOf(false) }

    // Scan controls
    var scanCode by remember { mutableStateOf("") }
    var scanNote by remember { mutableStateOf("") }
    var scanSelfie by remember { mutableStateOf<Bitmap?>(null) }
    var scanFeedback by remember { mutableStateOf<String?>(null) }
    var scanFeedbackErr by remember { mutableStateOf(false) }

    // Setup Request controls
    var showSetupPanel by remember { mutableStateOf(false) }
    var setupAction by remember { mutableStateOf("route") } // "route" | "checkpoint"
    var setupRouteName by remember { mutableStateOf("") }
    var setupCheckpointName by remember { mutableStateOf("") }
    var setupScanMode by remember { mutableStateOf("qr") }
    var setupRounds by remember { mutableStateOf("1") }
    var setupInterval by remember { mutableStateOf("0") }
    var setupSla by remember { mutableStateOf("0") }
    var setupRadius by remember { mutableStateOf("15") }
    var setupRequireGps by remember { mutableStateOf(true) }
    var setupRequireSelfie by remember { mutableStateOf(false) }
    var setupStrictMode by remember { mutableStateOf(false) }
    var setupNotes by remember { mutableStateOf("") }
    var setupFeedback by remember { mutableStateOf<String?>(null) }
    var setupFeedbackErr by remember { mutableStateOf(false) }
    var setupLatText by remember { mutableStateOf("") }
    var setupLngText by remember { mutableStateOf("") }

    fun loadStatus(routeOverride: Long? = selectedRouteId) {
        if (isLoading) return
        isLoading = true
        scope.launch {
            val query = routeOverride?.let { "?route_id=$it" }.orEmpty()
            val res = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.employeeRequest("GET", "/patrol/status$query", null, it.accessToken, it.deviceSessionId)
                }
            }
            if (canSetupRequest) {
                val reqRes = withContext(Dispatchers.IO) {
                    runtime.auth.authorized(accountReference) {
                        runtime.api.employeeRequest("GET", "/patrol/setup/requests", null, it.accessToken, it.deviceSessionId)
                    }
                }
                if (reqRes is MobileResult.Success) {
                    setupRequests = parseSetupRequests(reqRes.value)
                }
            }
            isLoading = false
            when (res) {
                is MobileResult.Success -> {
                    val parsed = parseGuardTourStatus(res.value)
                    state = parsed
                    selectedRouteId = parsed.activeRoute?.id ?: selectedRouteId ?: parsed.routes.firstOrNull()?.id
                }
                is MobileResult.Failure -> {
                    statusMessage = res.error.message
                    statusError = true
                }
            }
        }
    }

    LaunchedEffect(accountReference) {
        loadStatus(null)
    }

    // Live ticker text while round is ongoing
    var nowTick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state?.tourStatus) {
        while (state?.tourStatus.equals("ongoing", ignoreCase = true)) {
            nowTick = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Camera launchers
    val qrScannerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val scan = result.data?.let { IntentIntegrator.parseActivityResult(result.resultCode, it) }
        val raw = scan?.contents?.trim()
        if (raw.isNullOrBlank()) {
            scanFeedback = "QR checkpoint tidak terbaca atau dibatalkan."
            scanFeedbackErr = true
        } else {
            scanCode = raw
            scanFeedback = "Kode QR checkpoint siap disimpan."
            scanFeedbackErr = false
        }
    }
    val selfieCaptureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val bitmap = (result.data?.extras?.get("data") as? Bitmap)
            ?: result.data?.data?.let { uri ->
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                }.getOrNull()
            }
        if (bitmap != null) {
            scanSelfie = bitmap
            scanFeedback = "Foto selfie patroli siap dikirim."
            scanFeedbackErr = false
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra("android.intent.extras.CAMERA_FACING", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
            selfieCaptureLauncher.launch(intent)
        } else {
            scanFeedback = "Izin kamera diperlukan untuk selfie patroli."
            scanFeedbackErr = true
        }
    }

    val patrol = state
    val activeRoute = patrol?.activeRoute

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Hero KPI Card
        AttendancePanel(warm = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("PATROLI TERJADWAL", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = AttendanceColors.Teal, letterSpacing = 0.8.sp)
                        Text("Guard Tour", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = AttendanceColors.Navy)
                        Text(
                            patrol?.siteName?.ifBlank { null }?.let { "Site: $it · ${patrol.businessDate}" }
                                ?: (today?.site?.name?.let { "Site: $it" } ?: "Mengikuti Assignment aktif."),
                            fontSize = 12.sp,
                            color = AttendanceColors.Muted,
                        )
                    }
                    OutlinedButton(onClick = { loadStatus(selectedRouteId) }, enabled = !isLoading, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                        Text(if (isLoading) "Memuat..." else "Muat Ulang", fontSize = 11.5.sp)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuardTourKpiChip("Status", (patrol?.status ?: "standby").replace("_", " ").uppercase(), Modifier.weight(1f))
                    GuardTourKpiChip("Checkpoint", "${patrol?.completedCount ?: 0} / ${patrol?.totalCount ?: 0}", Modifier.weight(1f))
                    GuardTourKpiChip("Ronde", "${maxOf(patrol?.currentRound ?: 0, patrol?.nextRound ?: 1)} / ${patrol?.targetRounds ?: 1}", Modifier.weight(1f))
                }
                LinearProgressIndicator(
                    progress = { ((patrol?.percent ?: 0).coerceIn(0, 100)) / 100f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                    color = AttendanceColors.Teal,
                    trackColor = Color(0xFFE2E8F0),
                )
            }
        }

        // Route & Start Ronde Card
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ronde Aktif", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                val routes = patrol?.routes.orEmpty()
                if (routes.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { routeMenuOpen = true },
                            enabled = routes.size > 1 && !patrol?.tourStatus.equals("ongoing", true),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(activeRoute?.let { "${it.name} (${it.checkpointCount} titik)" } ?: "Pilih route")
                        }
                        DropdownMenu(expanded = routeMenuOpen, onDismissRequest = { routeMenuOpen = false }) {
                            routes.forEach { rt ->
                                DropdownMenuItem(
                                    text = { Text("${rt.name} · ${rt.checkpointCount} titik") },
                                    onClick = {
                                        routeMenuOpen = false
                                        selectedRouteId = rt.id
                                        loadStatus(rt.id)
                                    },
                                )
                            }
                        }
                    }
                }
                if (activeRoute != null) {
                    Text(
                        "${activeRoute.roundsPerShift} ronde/shift · interval ${activeRoute.roundIntervalMinutes} mnt · SLA ${activeRoute.slaWindowMinutes} mnt · " +
                            "${activeRoute.scanMode.uppercase()} · " +
                            if (activeRoute.requireGps) "GPS wajib" else "GPS opsional",
                        fontSize = 11.5.sp,
                        color = AttendanceColors.Muted,
                    )
                }
                if (gpsLat != null && gpsLng != null) {
                    Text("GPS siap · akurasi ±${gpsAccuracy?.toInt() ?: 0} m", fontSize = 11.5.sp, color = AttendanceColors.Teal, fontWeight = FontWeight.SemiBold)
                } else {
                    TextButton(onClick = onRequestGps, contentPadding = PaddingValues(0.dp)) {
                        Text("GPS belum siap — ketuk untuk ambil lokasi", fontSize = 11.5.sp, color = AttendanceColors.Blue)
                    }
                }

                statusMessage?.let { msg ->
                    Text(msg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (statusError) Color(0xFFDC2626) else Color(0xFF059669))
                }

                val isOngoing = patrol?.tourStatus.equals("ongoing", ignoreCase = true)
                Button(
                    enabled = !isBusy && (patrol?.canStart == true),
                    onClick = {
                        val rtId = activeRoute?.id ?: selectedRouteId ?: return@Button
                        isBusy = true
                        statusMessage = null
                        scope.launch {
                            val body = JSONObject()
                                .put("client_event_id", UUID.randomUUID().toString())
                                .put("route_id", rtId)
                                .put("started_at", Instant.now().toString())
                            val res = withContext(Dispatchers.IO) {
                                runtime.auth.authorized(accountReference) {
                                    runtime.api.employeeRequest("POST", "/patrol/start", body, it.accessToken, it.deviceSessionId)
                                }
                            }
                            isBusy = false
                            when (res) {
                                is MobileResult.Success -> {
                                    statusMessage = res.value.optString("message", "Ronde dimulai.")
                                    statusError = false
                                    loadStatus(rtId)
                                }
                                is MobileResult.Failure -> {
                                    statusMessage = res.error.message
                                    statusError = true
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Navy),
                ) {
                    Text(
                        if (isOngoing) "Ronde Sedang Berjalan (Tick ${nowTick % 60}s)"
                        else "Mulai Ronde ${patrol?.nextRound ?: 1}",
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (patrol != null && !patrol.checkinExists) {
                    Text("Check-in kehadiran diperlukan sebelum ronde dapat dimulai.", fontSize = 11.5.sp, color = Color(0xFFD97706))
                } else if (patrol != null && patrol.checkoutExists) {
                    Text("Shift sudah check-out; ronde ditutup.", fontSize = 11.5.sp, color = AttendanceColors.Muted)
                }

                // 1 Stage Peta & Simulator Video Patroli (Simulasi default open, Map Asli secondary tab)
                GuardTourPatrolStage(
                    checkpoints = patrol?.checkpoints.orEmpty(),
                    siteName = patrol?.siteName?.ifBlank { null } ?: today?.site?.name.orEmpty(),
                    routeName = activeRoute?.name.orEmpty(),
                    scanMode = activeRoute?.scanMode ?: "qr",
                    requireGps = activeRoute?.requireGps ?: false,
                    requireSelfie = activeRoute?.requireSelfie ?: false,
                    strictMode = activeRoute?.strictMode ?: false,
                    siteLatitude = today?.site?.lat,
                    siteLongitude = today?.site?.lng,
                    gpsLatitude = gpsLat,
                    gpsLongitude = gpsLng,
                    gpsAccuracyMeters = gpsAccuracy,
                    officerNames = listOfNotNull(officerName.takeIf { it.isNotBlank() }),
                )
            }
        }

        // Checkpoint Sequence List
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Daftar Checkpoint", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                val cps = patrol?.checkpoints.orEmpty()
                if (cps.isEmpty()) {
                    Text("Belum ada checkpoint pada route aktif.", fontSize = 12.sp, color = AttendanceColors.Muted)
                } else {
                    cps.forEach { cp ->
                        val (bg, fg, label) = when (cp.status.lowercase()) {
                            "done" -> Triple(Color(0xFFECFDF5), Color(0xFF059669), "SELESAI")
                            "next" -> Triple(Color(0xFFEFF6FF), Color(0xFF2563EB), "BERIKUTNYA")
                            else -> Triple(Color(0xFFF8FAFC), Color(0xFF64748B), "MENUNGGU")
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = bg, border = BorderStroke(1.dp, fg.copy(alpha = 0.25f)), modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("#${cp.sequenceNo} ${cp.name}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy)
                                    Text("Radius ${cp.radiusMeters} m${cp.scannedAt?.let { " · $it" } ?: ""}", fontSize = 11.sp, color = AttendanceColors.Muted)
                                }
                                Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = fg)
                            }
                        }
                    }
                }
            }
        }

        // Catat Scan Checkpoint
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Catat Scan Checkpoint", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                OutlinedTextField(
                    value = scanCode,
                    onValueChange = { scanCode = it },
                    label = { Text("Kode QR atau UID NFC Checkpoint") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val activity = context as? Activity
                            if (activity != null) {
                                qrScannerLauncher.launch(IntentIntegrator(activity).apply {
                                    setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
                                    setPrompt("Pindai QR Checkpoint Guard Tour")
                                    setBeepEnabled(false)
                                    setOrientationLocked(true)
                                }.createScanIntent())
                            } else {
                                scanFeedback = "Scanner kamera tidak tersedia di context ini."; scanFeedbackErr = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Scan QR", fontSize = 12.sp) }
                    if (activeRoute?.requireSelfie == true) {
                        OutlinedButton(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                    val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                                        putExtra("android.intent.extras.CAMERA_FACING", 1)
                                        putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
                                    }
                                    selfieCaptureLauncher.launch(intent)
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text(if (scanSelfie != null) "Selfie Siap ✓" else "Ambil Selfie", fontSize = 12.sp) }
                    }
                }
                scanSelfie?.let { bmp ->
                    Image(bmp.asImageBitmap(), "Selfie checkpoint", Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(10.dp)))
                }
                OutlinedTextField(
                    value = scanNote,
                    onValueChange = { if (it.length <= 500) scanNote = it },
                    label = { Text("Catatan checkpoint (opsional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                scanFeedback?.let { msg ->
                    Text(msg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (scanFeedbackErr) Color(0xFFDC2626) else Color(0xFF059669))
                }
                Button(
                    enabled = !isBusy && (patrol?.canScan == true),
                    onClick = {
                        val trimmed = scanCode.trim()
                        if (trimmed.isBlank()) { scanFeedback = "Isi atau scan kode QR/UID NFC terlebih dahulu."; scanFeedbackErr = true; return@Button }
                        if (activeRoute?.requireGps == true && (gpsLat == null || gpsLng == null)) {
                            onRequestGps()
                            scanFeedback = "GPS wajib untuk route ini. Tunggu lokasi terbaca lalu kirim lagi."; scanFeedbackErr = true; return@Button
                        }
                        if (activeRoute?.requireSelfie == true && scanSelfie == null) {
                            scanFeedback = "Selfie wajib diambil sebelum mengirim scan."; scanFeedbackErr = true; return@Button
                        }
                        isBusy = true
                        scanFeedback = null
                        scope.launch {
                            val body = JSONObject()
                                .put("client_event_id", UUID.randomUUID().toString())
                                .put("tour_id", patrol?.tourId ?: 0)
                                .put("method", activeRoute?.scanMode ?: "qr")
                                .put("scan_data", trimmed)
                                .put("scan_proof", patrol?.scanProofValue.orEmpty())
                                .put("device_timestamp", Instant.now().toString())
                                .put("note", scanNote.trim())
                            if (gpsLat != null && gpsLng != null) {
                                body.put("lat", gpsLat).put("lng", gpsLng).put("accuracy", gpsAccuracy?.toInt() ?: 15)
                            }
                            scanSelfie?.let { body.put("selfie_base64", it.toGuardTourBase64()) }
                            val res = withContext(Dispatchers.IO) {
                                runtime.auth.authorized(accountReference) {
                                    runtime.api.employeeRequest("POST", "/patrol/scan", body, it.accessToken, it.deviceSessionId)
                                }
                            }
                            isBusy = false
                            when (res) {
                                is MobileResult.Success -> {
                                    scanCode = ""
                                    scanNote = ""
                                    scanSelfie = null
                                    scanFeedback = res.value.optString("message", "Scan checkpoint tersimpan.")
                                    scanFeedbackErr = false
                                    loadStatus(selectedRouteId)
                                }
                                is MobileResult.Failure -> {
                                    scanFeedback = res.error.message
                                    scanFeedbackErr = true
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Teal),
                ) {
                    Text(if (isBusy) "Menyimpan..." else "Simpan Scan Checkpoint", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Riwayat Scan & Ronde
        AttendancePanel {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Scan Ronde Aktif", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                val scans = patrol?.recentScans.orEmpty().reversed()
                if (scans.isEmpty()) {
                    Text("Belum ada scan pada ronde aktif.", fontSize = 12.sp, color = AttendanceColors.Muted)
                } else {
                    scans.take(15).forEach { s ->
                        Text(
                            "${s.timestamp} · #${s.checkpointSequence} ${s.checkpointName} · ${s.method.uppercase()} · ${s.validationStatus}" +
                                (s.gpsDistanceM?.let { " · ${it.toInt()} m" } ?: "") +
                                (s.note?.let { " · $it" } ?: ""),
                            fontSize = 11.5.sp,
                            color = AttendanceColors.Navy,
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text("Riwayat Ronde Terbaru", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AttendanceColors.Navy)
                val hist = patrol?.history.orEmpty()
                if (hist.isEmpty()) {
                    Text("Belum ada riwayat ronde.", fontSize = 12.sp, color = AttendanceColors.Muted)
                } else {
                    hist.take(5).forEach { h ->
                        val rtName = patrol?.routes?.firstOrNull { it.id == h.routeId }?.name ?: "Route"
                        Text(
                            "${h.date} · $rtName · Ronde ${h.roundNo} · ${h.status} · ${h.completedCheckpoints}/${h.totalCheckpoints} titik",
                            fontSize = 11.5.sp,
                            color = AttendanceColors.Muted,
                        )
                    }
                }
            }
        }

        // Guard Tour Setup Request (jika diizinkan capability patrol.guard_tour_setup)
        if (canSetupRequest) {
            AttendancePanel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Ajukan Setup Route", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                            Text("Menunggu persetujuan Admin sebelum diterapkan.", fontSize = 11.5.sp, color = AttendanceColors.Muted)
                        }
                        TextButton(onClick = { showSetupPanel = !showSetupPanel }) {
                            Text(if (showSetupPanel) "Tutup Form" else "Buka Form")
                        }
                    }

                    if (showSetupPanel) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = setupAction == "route", onClick = { setupAction = "route" }, label = { Text("Route Baru") })
                            FilterChip(selected = setupAction == "checkpoint", onClick = { setupAction = "checkpoint" }, label = { Text("Tambah Checkpoint") })
                        }
                        if (setupAction == "route") {
                            OutlinedTextField(setupRouteName, { setupRouteName = it }, label = { Text("Nama route") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        } else {
                            Text("Route tujuan: ${activeRoute?.name ?: "Belum dipilih"}", fontSize = 12.sp, color = AttendanceColors.Navy, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedTextField(setupCheckpointName, { setupCheckpointName = it }, label = { Text("Nama checkpoint") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                        if (setupAction == "route") {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = setupScanMode == "qr", onClick = { setupScanMode = "qr" }, label = { Text("Mode QR") })
                                FilterChip(selected = setupScanMode == "nfc", onClick = { setupScanMode = "nfc" }, label = { Text("Mode NFC") })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(setupRounds, { setupRounds = it.filter(Char::isDigit) }, label = { Text("Ronde/shift") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                OutlinedTextField(setupInterval, { setupInterval = it.filter(Char::isDigit) }, label = { Text("Interval (mnt)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(setupSla, { setupSla = it.filter(Char::isDigit) }, label = { Text("SLA (mnt)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                                OutlinedTextField(setupRadius, { setupRadius = it.filter(Char::isDigit) }, label = { Text("Radius (m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(setupRequireGps, { setupRequireGps = it }); Text("Validasi GPS", fontSize = 12.sp) }
                            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(setupRequireSelfie, { setupRequireSelfie = it }); Text("Wajib Selfie", fontSize = 12.sp) }
                            Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(setupStrictMode, { setupStrictMode = it }); Text("Urutan Ketat", fontSize = 12.sp) }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(setupLatText, { setupLatText = it }, label = { Text("Latitude") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(setupLngText, { setupLngText = it }, label = { Text("Longitude") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedButton(onClick = {
                            if (gpsLat != null && gpsLng != null) {
                                setupLatText = gpsLat.toString()
                                setupLngText = gpsLng.toString()
                                setupFeedback = "Koordinat GPS terisi."; setupFeedbackErr = false
                            } else {
                                onRequestGps()
                                setupFeedback = "Mengambil GPS… ketuk lagi sebentar."; setupFeedbackErr = false
                            }
                        }) { Text("Ambil Koordinat Lokasi Saat Ini") }

                        OutlinedTextField(setupNotes, { setupNotes = it }, label = { Text("Catatan untuk Admin") }, maxLines = 2, modifier = Modifier.fillMaxWidth())

                        setupFeedback?.let { msg ->
                            Text(msg, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (setupFeedbackErr) Color(0xFFDC2626) else Color(0xFF059669))
                        }
                        Button(
                            enabled = !isBusy,
                            onClick = {
                                val cpName = setupCheckpointName.trim()
                                if (cpName.isBlank()) { setupFeedback = "Nama checkpoint wajib diisi."; setupFeedbackErr = true; return@Button }
                                if (setupAction == "route" && setupRouteName.trim().isBlank()) { setupFeedback = "Nama route wajib diisi."; setupFeedbackErr = true; return@Button }
                                val effectiveLat = setupLatText.trim().ifBlank { gpsLat?.toString().orEmpty() }
                                val effectiveLng = setupLngText.trim().ifBlank { gpsLng?.toString().orEmpty() }
                                isBusy = true
                                scope.launch {
                                    val body = JSONObject()
                                        .put("setup_action", setupAction)
                                        .put("checkpoint_name", cpName)
                                        .put("notes", setupNotes.trim())
                                    if (setupAction == "checkpoint") {
                                        body.put("route_id", activeRoute?.id ?: selectedRouteId ?: 0)
                                        body.put("require_gps", if (activeRoute?.requireGps == true) 1 else 0)
                                    } else {
                                        body.put("route_name", setupRouteName.trim())
                                            .put("scan_mode", setupScanMode)
                                            .put("rounds_per_shift", setupRounds.toIntOrNull() ?: 1)
                                            .put("round_interval_minutes", setupInterval.toIntOrNull() ?: 0)
                                            .put("sla_window_minutes", setupSla.toIntOrNull() ?: 0)
                                            .put("radius_meters", setupRadius.ifBlank { "15" })
                                            .put("require_gps", if (setupRequireGps) 1 else 0)
                                            .put("require_selfie", if (setupRequireSelfie) 1 else 0)
                                            .put("strict_mode", if (setupStrictMode) 1 else 0)
                                    }
                                    if (effectiveLat.isNotBlank() && effectiveLng.isNotBlank()) {
                                        body.put("latitude", effectiveLat).put("longitude", effectiveLng)
                                    }
                                    val res = withContext(Dispatchers.IO) {
                                        runtime.auth.authorized(accountReference) {
                                            runtime.api.employeeRequest("POST", "/patrol/setup/request", body, it.accessToken, it.deviceSessionId)
                                        }
                                    }
                                    isBusy = false
                                    when (res) {
                                        is MobileResult.Success -> {
                                            setupRouteName = ""; setupCheckpointName = ""; setupNotes = ""
                                            setupFeedback = res.value.optString("message", "Pengajuan setup dikirim.")
                                            setupFeedbackErr = false
                                            loadStatus(selectedRouteId)
                                        }
                                        is MobileResult.Failure -> {
                                            setupFeedback = res.error.message
                                            setupFeedbackErr = true
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Navy),
                        ) { Text("Kirim Pengajuan Setup") }
                    }

                    if (setupRequests.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Status Pengajuan Setup", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AttendanceColors.Navy)
                        setupRequests.forEach { req ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${req.statusLabel} · ${req.actionLabel} · ${req.routeName} / ${req.checkpointName}", fontSize = 11.5.sp, color = AttendanceColors.Navy)
                                    req.reviewedNote?.let { Text(it, fontSize = 11.sp, color = Color(0xFFDC2626)) }
                                }
                                if (req.status.equals("rejected", ignoreCase = true)) {
                                    TextButton(onClick = {
                                        scope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                runtime.auth.authorized(accountReference) {
                                                    runtime.api.employeeRequest("POST", "/patrol/setup/request/${req.id}/clear-rejected", JSONObject(), it.accessToken, it.deviceSessionId)
                                                }
                                            }
                                            if (res is MobileResult.Success) loadStatus(selectedRouteId)
                                        }
                                    }) { Text("Bersihkan", fontSize = 11.sp) }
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
private fun GuardTourKpiChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontSize = 10.sp, color = AttendanceColors.Muted, fontWeight = FontWeight.SemiBold)
            Text(value, fontSize = 13.sp, color = AttendanceColors.Navy, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}
