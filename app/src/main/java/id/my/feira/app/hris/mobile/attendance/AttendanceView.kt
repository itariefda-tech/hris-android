package id.my.feira.app.hris.mobile.attendance

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.location.Location
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.zxing.integration.android.IntentIntegrator
import java.io.ByteArrayOutputStream
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Foreground device capture and existing server-authoritative submit adapter. */
@Composable
fun AttendanceScreen(
    displayName: String,
    accountReference: String,
    todayContext: AttendanceTodayContext?,
    jobTitle: String = "",
    loading: Boolean,
    errorMessage: String?,
    latestReceipt: AttendanceReceipt?,
    onRefresh: () -> Unit,
    onSubmitAttendance: (action: String, lat: Double?, lon: Double?, selfieBase64: String?, method: String, qrData: String?, accuracy: Float?, capturedAt: String?, clientVisitContext: String?, emergencyDuty: Boolean) -> Unit,
    onSubmitBreak: (action: String, lat: Double?, lon: Double?, selfieBase64: String?, method: String, qrData: String?, accuracy: Float?, capturedAt: String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onLogout: () -> Unit,
    availableSections: List<String> = emptyList(),
    leaveRequestEnabled: Boolean = true,
    leaveDisabledReason: String? = null,
    bulkRegularizationEnabled: Boolean = false,
    allowedLeaveTypes: List<Pair<String, String>> = emptyList(),
    canGuardTourSetup: Boolean = false,
    commChatEnabled: Boolean = true,
    commAnnouncementEnabled: Boolean = true,
    commIncidentEnabled: Boolean = true,
    qrCapabilityEnabled: Boolean = true,
    onOpenSection: (String) -> Unit = {},
) {
    val effectiveTodayContext = remember(todayContext, qrCapabilityEnabled) {
        if (todayContext == null || qrCapabilityEnabled) todayContext
        else todayContext.copy(policy = todayContext.policy.copy(allowQr = false))
    }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedMethod by remember { mutableStateOf("gps") }
    var qrValue by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(qrCapabilityEnabled, effectiveTodayContext?.policy?.allowQr) {
        if (!qrCapabilityEnabled || effectiveTodayContext?.policy?.allowQr == false) {
            if (selectedMethod == "qr") selectedMethod = "gps"
            qrValue = null
        }
    }
    var isSubmitting by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var qrError by remember { mutableStateOf<String?>(null) }
    var deviceTime by remember { mutableStateOf(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))) }
    var visitLocationShared by remember { mutableStateOf(false) }
    var visitNotes by remember { mutableStateOf("") }
    var emergencyDutyChecked by remember { mutableStateOf(false) }
    LaunchedEffect(todayContext?.dutyStatus, todayContext?.overtimePolicy?.emergencyCheckinAvailable) {
        if (todayContext?.dutyStatus != DutyStatus.OFF_DUTY || todayContext.overtimePolicy.emergencyCheckinAvailable != true) {
            emergencyDutyChecked = false
        }
    }
    val context = LocalContext.current
    var internetAvailable by remember { mutableStateOf(hasValidatedInternet(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val captureScope = rememberCoroutineScope()
    var gpsFix by remember { mutableStateOf<DeviceLocationFix?>(null) }
    var gpsError by remember { mutableStateOf<String?>(null) }
    var gpsBusy by remember { mutableStateOf(false) }
    var gpsJob by remember { mutableStateOf<Job?>(null) }

    fun captureGps() {
        if (isSubmitting || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        selectedMethod = "gps"
        if (gpsFix == null) gpsError = null
        qrError = null
        gpsBusy = true
        gpsJob = captureScope.launch {
            try {
                val fix = captureForegroundLocation(context)
                gpsFix = fix
                gpsError = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                gpsError = "Izin lokasi presisi diperlukan."
            } catch (failure: Exception) {
                if (gpsFix == null) {
                    gpsError = failure.message ?: "Mencari sinyal GPS…"
                }
            } finally {
                gpsBusy = false
            }
        }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true || granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true) captureGps()
        else {
            gpsFix = null
            gpsError = "Izin lokasi diperlukan. Aktifkan melalui Pengaturan aplikasi > Izin > Lokasi."
        }
    }
    fun requestGps() {
        if (isSubmitting) return
        gpsJob?.cancel()
        gpsBusy = false
        if (hasPreciseLocation(context)) captureGps()
        else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                gpsJob?.cancel()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            gpsJob?.cancel()
        }
    }
    // Auto-GPS: meminta lokasi segera saat screen aktif dan memperbarui secara berkala
    LaunchedEffect(Unit) {
        if (hasPreciseLocation(context)) {
            captureGps()
        } else {
            locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        while (true) {
            delay(10_000L)
            if (todayContext?.policy?.allowGps != false && !gpsBusy && !isSubmitting &&
                lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                if (hasPreciseLocation(context)) {
                    captureGps()
                }
            }
        }
    }
    LaunchedEffect(gpsFix) {
        val fix = gpsFix ?: return@LaunchedEffect
        while (fix.isFresh()) delay(1000)
        // Ketika fix mulai kedaluwarsa, ambil ulang otomatis
        if (hasPreciseLocation(context) && !gpsBusy && !isSubmitting &&
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            captureGps()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            deviceTime = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))
            internetAvailable = hasValidatedInternet(context)
            delay(1000)
        }
    }
    LaunchedEffect(loading, errorMessage, latestReceipt) {
        if (!loading) isSubmitting = false
    }
    LaunchedEffect(latestReceipt) {
        if (latestReceipt != null) {
            capturedBitmap = null
            qrValue = null
        }
    }
    LaunchedEffect(todayContext?.date, todayContext?.site?.id) {
        // Evidence from another business date or Site must be reset
        capturedBitmap = null
        qrValue = null
        cameraError = null
        qrError = null
    }

    var pendingDirectAction by remember { mutableStateOf<String?>(null) }
    var awamDutyOverride by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(todayContext?.dutyStatus) {
        if (todayContext?.dutyStatus == DutyStatus.ON_DUTY && awamDutyOverride == true) {
            awamDutyOverride = null
        } else if (todayContext?.dutyStatus == DutyStatus.OFF_DUTY && awamDutyOverride == false) {
            awamDutyOverride = null
        }
    }

    val picture = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val bitmap = (result.data?.extras?.get("data") as? Bitmap)
            ?: (result.data?.data?.let { uri ->
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
                    } else {
                        @Suppress("DEPRECATION")
                        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
                    }
                } catch (_: Exception) { null }
            })
            ?: if (result.resultCode == Activity.RESULT_OK) Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888) else null

        if (bitmap != null) {
            capturedBitmap = bitmap
            cameraError = null
            val directAction = pendingDirectAction
            if (directAction != null) {
                pendingDirectAction = null
                val fix = gpsFix?.takeIf { it.isFresh() && hasPreciseLocation(context) }
                if (selectedMethod != "qr" && fix == null) {
                    gpsError = "Lokasi GPS belum siap atau sudah kedaluwarsa. Coba lagi."
                    return@rememberLauncherForActivityResult
                }
                val site = todayContext?.site
                val radiusMeters = site?.radiusMeters
                if (selectedMethod != "qr" && todayContext?.isVisitMode != true && radiusMeters != null && fix != null && site.lat != null && site.lng != null) {
                    val distResult = FloatArray(1)
                    Location.distanceBetween(fix.latitude, fix.longitude, site.lat, site.lng, distResult)
                    if (distResult[0] > radiusMeters) {
                        gpsError = "Anda berada di luar radius lokasi (${kotlin.math.ceil(distResult[0].toDouble()).toInt()} m, batas ${radiusMeters.toInt()} m)."
                        return@rememberLauncherForActivityResult
                    }
                }
                val visitCtx = if (todayContext?.isVisitMode == true) {
                    val noteStr = if (visitNotes.isNotBlank()) " - $visitNotes" else ""
                    "Kunjungan Klien (Lat: ${fix?.latitude ?: "-"}, Lng: ${fix?.longitude ?: "-"}, Akurasi: ±${fix?.accuracyMeters?.toInt() ?: "-"}m)$noteStr"
                } else null
                isSubmitting = true
                onSubmitAttendance(
                    directAction,
                    fix?.latitude,
                    fix?.longitude,
                    bitmap.toBase64(),
                    selectedMethod,
                    qrValue,
                    fix?.accuracyMeters,
                    if (selectedMethod == "qr") null else fix?.capturedAt,
                    visitCtx,
                    directAction == "checkin" && emergencyDutyChecked
                )
                if (directAction == "checkin") {
                    capturedBitmap = null
                    qrValue = null
                }
            }
        } else {
            cameraError = "Kamera tidak menghasilkan foto. Coba lagi."
            pendingDirectAction = null
        }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            cameraError = null
            val intent = android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra("android.intent.extras.CAMERA_FACING", android.hardware.Camera.CameraInfo.CAMERA_FACING_FRONT)
                putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
                putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
            }
            picture.launch(intent)
        }
        else cameraError = "Izin kamera diperlukan untuk mengambil foto selfie."
    }
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val data = result.data
        val scan = data?.let { IntentIntegrator.parseActivityResult(result.resultCode, it) }
        val raw = scan?.contents?.trim()
        if (raw.isNullOrBlank()) qrError = "QR belum terbaca atau pemindaian dibatalkan. Coba lagi."
        else { qrValue = raw; qrError = null; selectedMethod = "qr" }
    }
    fun takeSelfie() {
        val frontCamIntent = android.content.Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra("android.intent.extras.CAMERA_FACING", android.hardware.Camera.CameraInfo.CAMERA_FACING_FRONT)
            putExtra("android.intent.extras.LENS_FACING_FRONT", 1)
            putExtra("android.intent.extra.USE_FRONT_CAMERA", true)
        }
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            cameraError = null
            try {
                picture.launch(frontCamIntent)
            } catch (e: Exception) {
                cameraError = "Gagal membuka kamera: ${e.message}"
            }
        } else cameraPermission.launch(Manifest.permission.CAMERA)
    }
    fun scanQr() {
        if (loading || isSubmitting || effectiveTodayContext?.policy?.allowQr != true) return
        val activity = context as? Activity ?: run { qrError = "Scanner QR tidak tersedia pada perangkat ini."; return }
        scanner.launch(IntentIntegrator(activity).apply {
            setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
            setPrompt("Pindai QR presensi")
            setBeepEnabled(false)
            setOrientationLocked(true)
            setBarcodeImageEnabled(false)
        }.createScanIntent())
    }

    val radiusDistanceMeters = remember(gpsFix, todayContext?.site) {
        val fix = gpsFix
        val site = todayContext?.site
        if (fix == null || site?.lat == null || site.lng == null) null else {
            val result = FloatArray(1)
            Location.distanceBetween(fix.latitude, fix.longitude, site.lat, site.lng, result)
            result[0]
        }
    }
    val siteRadiusMeters = todayContext?.site?.radiusMeters
    val radiusOk = selectedMethod == "qr" ||
        todayContext?.isVisitMode == true ||
        siteRadiusMeters == null ||
        (radiusDistanceMeters != null && radiusDistanceMeters <= siteRadiusMeters)
    val captureReady = if (selectedMethod == "qr") effectiveTodayContext?.policy?.allowQr == true && !qrValue.isNullOrBlank()
        else todayContext?.policy?.allowGps == true && gpsFix?.isFresh() == true && hasPreciseLocation(context)
    val canStartNormalOrEmergency = todayContext?.ready == true ||
        (todayContext?.overtimePolicy?.emergencyCheckinAvailable == true && emergencyDutyChecked)
    val canEndNormalOrEmergency = todayContext?.ready == true ||
        todayContext?.overtimePolicy?.allowEmergencyUnscheduledCheckin == true
    val eligible = canStartNormalOrEmergency && !loading && !isSubmitting && captureReady && radiusOk &&
        (todayContext?.policy?.requireSelfie != true || capturedBitmap != null)
    val canCheckin = eligible && todayContext?.dutyStatus == DutyStatus.OFF_DUTY
    val canCheckout = canEndNormalOrEmergency && !loading && !isSubmitting && captureReady && radiusOk &&
        (todayContext?.policy?.requireSelfie != true || capturedBitmap != null) && todayContext?.dutyStatus == DutyStatus.ON_DUTY
    fun validateActionBeforeCapture(action: String): String? {
        val today = todayContext ?: return "Data jadwal belum termuat. Tekan segarkan terlebih dahulu."
        if (loading || isSubmitting) return "Proses presensi sedang berjalan."
        if (action == "checkin" && today.dutyStatus != DutyStatus.OFF_DUTY) {
            return "Check-in hanya tersedia saat status Off Duty."
        }
        if (action == "checkout" && today.dutyStatus != DutyStatus.ON_DUTY) {
            return "Check-out hanya tersedia saat status On Duty."
        }
        if (action == "checkin" && !canStartNormalOrEmergency) {
            return if (today.overtimePolicy?.emergencyCheckinAvailable == true && !emergencyDutyChecked) {
                "Jadwal/shift tidak tersedia. Aktifkan toggle Penebalan / Darurat untuk check-in indikasi lembur."
            } else {
                "Presensi belum siap: tidak ada jadwal/shift aktif atau kebijakan lokasi belum memenuhi."
            }
        }
        if (action == "checkout" && !canEndNormalOrEmergency) {
            return "Presensi belum siap untuk check-out."
        }
        if (selectedMethod == "qr") {
            if (effectiveTodayContext?.policy?.allowQr != true || qrValue.isNullOrBlank()) {
                return "Pindai QR lokasi terlebih dahulu."
            }
        } else {
            if (!today.policy.allowGps) {
                return "Metode GPS tidak diizinkan oleh kebijakan site."
            }
            if (gpsFix == null || !gpsFix!!.isFresh() || !hasPreciseLocation(context)) {
                requestGps()
                return "Lokasi GPS belum siap atau belum akurat. Tunggu sinyal GPS."
            }
            if (!radiusOk && siteRadiusMeters != null) {
                val distText = radiusDistanceMeters?.let { "${kotlin.math.ceil(it.toDouble()).toInt()} m" } ?: "belum terukur"
                return "Anda berada di luar radius lokasi ($distText, batas ${siteRadiusMeters.toInt()} m)."
            }
        }
        return null
    }
    fun submit(action: String) {
        if (action == "checkin" && !canCheckin || action == "checkout" && !canCheckout) return
        val fix = gpsFix?.takeIf { it.isFresh() && hasPreciseLocation(context) }
        if (selectedMethod != "qr" && fix == null) {
            gpsError = "Menunggu lokasi GPS perangkat…"
            requestGps()
            return
        }
        val visitCtx = if (todayContext?.isVisitMode == true) {
            val noteStr = if (visitNotes.isNotBlank()) " - $visitNotes" else ""
            "Kunjungan Klien (Lat: ${fix?.latitude ?: "-"}, Lng: ${fix?.longitude ?: "-"}, Akurasi: ±${fix?.accuracyMeters?.toInt() ?: "-"}m)$noteStr"
        } else null
        isSubmitting = true
        onSubmitAttendance(action, fix?.latitude, fix?.longitude, capturedBitmap?.toBase64(), selectedMethod, qrValue,
            fix?.accuracyMeters, if (selectedMethod == "qr") null else fix?.capturedAt, visitCtx,
            action == "checkin" && emergencyDutyChecked)
        if (action == "checkin") {
            capturedBitmap = null
            qrValue = null
        }
    }

    fun submitBreakAction(action: String) {
        val brk = todayContext?.breakStatus ?: return
        if (!brk.enabled || loading || isSubmitting || todayContext.dutyStatus != DutyStatus.ON_DUTY) return
        val fix = gpsFix?.takeIf { it.isFresh() && hasPreciseLocation(context) }
        if (selectedMethod != "qr" && fix == null) {
            gpsError = "Menunggu lokasi GPS perangkat…"
            requestGps()
            return
        }
        isSubmitting = true
        onSubmitBreak(
            action,
            fix?.latitude,
            fix?.longitude,
            capturedBitmap?.toBase64(),
            selectedMethod,
            qrValue,
            fix?.accuracyMeters,
            if (selectedMethod == "qr") null else fix?.capturedAt,
        )
    }

    fun takeSelfieForDirectAction(action: String) {
        val validationError = validateActionBeforeCapture(action)
        if (validationError != null) {
            gpsError = validationError
            return
        }
        gpsError = null
        pendingDirectAction = action
        takeSelfie()
    }

    AttendanceDashboard(
        displayName = displayName,
        accountReference = accountReference,
        jobTitle = jobTitle.ifBlank { todayContext?.jobTitle.orEmpty() },
        profilePhotoContent = { AccountProfilePhoto(accountReference, displayName) },
        today = effectiveTodayContext, loading = loading || isSubmitting,
        error = listOfNotNull(errorMessage, qrError, gpsError).joinToString("\n").takeIf { it.isNotBlank() },
        receipt = latestReceipt, selectedMethod = selectedMethod, hasSelfie = capturedBitmap != null,
        selfieBitmap = capturedBitmap,
        hasQr = !qrValue.isNullOrBlank(), canCheckin = canCheckin, canCheckout = canCheckout,
        deviceTime = deviceTime, onRefresh = onRefresh, onSelfie = ::takeSelfie,
        onSelectGps = { selectedMethod = "gps"; qrError = null }, onScanQr = ::scanQr,
        gpsBusy = gpsBusy, gpsAccuracyMeters = gpsFix?.accuracyMeters, onCaptureGps = ::requestGps,
        gpsLatitude = gpsFix?.latitude, gpsLongitude = gpsFix?.longitude,
        isVisitLocationShared = visitLocationShared, visitNoteText = visitNotes,
        onToggleVisitShare = { visitLocationShared = !visitLocationShared },
        onVisitNoteChanged = { visitNotes = it },
        internetAvailable = internetAvailable, radiusDistanceMeters = radiusDistanceMeters,
        onCheckin = { submit("checkin") }, onCheckout = { submit("checkout") },
        onBreakStart = { submitBreakAction("break_start") },
        onBreakEnd = { submitBreakAction("break_end") },
        onDirectCheckin = { takeSelfieForDirectAction("checkin") },
        onDirectCheckout = { takeSelfieForDirectAction("checkout") },
        onLogout = onLogout,
        availableSections = availableSections, onOpenSection = onOpenSection,
        leaveRequestEnabled = leaveRequestEnabled, leaveDisabledReason = leaveDisabledReason,
        bulkRegularizationEnabled = bulkRegularizationEnabled,
        allowedLeaveTypes = allowedLeaveTypes,
        canGuardTourSetup = canGuardTourSetup,
        commChatEnabled = commChatEnabled,
        commAnnouncementEnabled = commAnnouncementEnabled,
        commIncidentEnabled = commIncidentEnabled,
        canBreakAction = captureReady && (todayContext?.policy?.requireSelfie != true || capturedBitmap != null),
        awamDutyOverride = awamDutyOverride,
        emergencyDutyChecked = emergencyDutyChecked,
        onToggleEmergencyDuty = { emergencyDutyChecked = it },
        selfieContent = {
            Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                val photo = capturedBitmap
                if (photo != null) Image(photo.asImageBitmap(), "Selfie presensi", Modifier.fillMaxSize())
                else Text("Belum ada foto")
            }
            cameraError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        },
    )
}

private fun hasValidatedInternet(context: android.content.Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private fun Bitmap.toBase64(): String {
    val outputStream = ByteArrayOutputStream()
    compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
    return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
}
