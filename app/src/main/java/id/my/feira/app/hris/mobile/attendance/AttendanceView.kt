package id.my.feira.app.hris.mobile.attendance

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.zxing.integration.android.IntentIntegrator
import java.io.ByteArrayOutputStream

@Composable
fun AttendanceScreen(
    todayContext: AttendanceTodayContext?,
    loading: Boolean,
    errorMessage: String?,
    latestReceipt: AttendanceReceipt?,
    onRefresh: () -> Unit,
    onSubmitAttendance: (action: String, lat: Double?, lon: Double?, selfieBase64: String?, method: String, qrData: String?) -> Unit,
    onLogout: () -> Unit,
) {
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var currentLat by remember { mutableStateOf<Double?>(null) }
    var currentLon by remember { mutableStateOf<Double?>(null) }
    var selectedMethod by remember { mutableStateOf("gps") }
    var qrValue by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var qrError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null) {
            capturedBitmap = bitmap
            cameraError = null
        } else {
            cameraError = "Kamera tidak menghasilkan foto. Coba lagi."
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            cameraError = null
            takePictureLauncher.launch(null)
        } else {
            cameraError = "Izin kamera diperlukan untuk mengambil foto selfie."
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        // If granted, we could fetch location
    }

    val qrScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val activity = context as? Activity
        if (activity == null) {
            qrError = "Scanner QR tidak dapat dijalankan pada konteks saat ini."
            return@rememberLauncherForActivityResult
        }
        val scanResult = IntentIntegrator.parseActivityResult(result.resultCode, data)
        if (scanResult == null) {
            qrError = "Pemindaian QR dibatalkan."
            return@rememberLauncherForActivityResult
        }
        val raw = scanResult.contents?.trim()
        if (raw.isNullOrBlank()) {
            qrError = "QR tidak terbaca. Coba pindai ulang."
            return@rememberLauncherForActivityResult
        }
        qrValue = raw
        qrError = null
        selectedMethod = "qr"
    }

    fun launchQrScanner() {
        val activity = context as? Activity ?: run {
            qrError = "Scanner QR tidak tersedia pada perangkat ini."
            return
        }
        val integrator = IntentIntegrator(activity).apply {
            setDesiredBarcodeFormats(IntentIntegrator.QR_CODE)
            setPrompt("Pindai QR presensi")
            setBeepEnabled(false)
            setOrientationLocked(true)
            setBarcodeImageEnabled(false)
        }
        qrScanLauncher.launch(integrator.createScanIntent())
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.Start,
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Presensi Karyawan",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = todayContext?.date ?: "Memuat...",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            OutlinedButton(onClick = onLogout) {
                Text("Keluar", fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (loading && todayContext == null) {
            Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }

        if (errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            ) {
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(12.dp),
                    fontSize = 14.sp,
                )
            }
        }

        // Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = when (todayContext?.dutyStatus) {
                    DutyStatus.ON_DUTY -> MaterialTheme.colorScheme.secondaryContainer
                    DutyStatus.SHIFT_CLOSED -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
            ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "Status Kehadiran Hari Ini", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(4.dp))
                val statusText = when (todayContext?.dutyStatus) {
                    DutyStatus.ON_DUTY -> "SEDANG DINAS (ON DUTY)"
                    DutyStatus.SHIFT_CLOSED -> "SELESAI DINAS (CLOSED)"
                    else -> "BELUM ABSEN (OFF DUTY)"
                }
                Text(
                    text = statusText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = when (todayContext?.dutyStatus) {
                        DutyStatus.ON_DUTY -> MaterialTheme.colorScheme.secondary
                        DutyStatus.SHIFT_CLOSED -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.error
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "Masuk: ${todayContext?.checkinTime ?: "--:--"}", fontSize = 14.sp)
                    Text(text = "Pulang: ${todayContext?.checkoutTime ?: "--:--"}", fontSize = 14.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Site & Shift Info
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "Penempatan & Jadwal", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = "Site: ${todayContext?.site?.name ?: "Belum ada site"}", fontSize = 14.sp)
                Text(
                    text = "Shift: ${todayContext?.shift?.name ?: "-"} (${todayContext?.shift?.startTime ?: "--"} - ${todayContext?.shift?.endTime ?: "--"})",
                    fontSize = 14.sp,
                )
                if (todayContext?.site?.radiusMeters != null) {
                    Text(text = "Radius Geofence: ${todayContext.site.radiusMeters.toInt()} meter", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Attendance Method Section
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "Metode Presensi", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { selectedMethod = "gps" },
                        enabled = todayContext?.policy?.allowGps != false,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedMethod == "gps") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selectedMethod == "gps") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Text("GPS")
                    }
                    Button(
                        onClick = { if (todayContext?.policy?.allowQr == true) launchQrScanner() else qrError = "QR belum tersedia untuk struktur absen ini." },
                        enabled = todayContext?.policy?.allowQr == true,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedMethod == "qr") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (selectedMethod == "qr") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    ) {
                        Text("QR")
                    }
                }
                if (selectedMethod == "qr") {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = qrValue ?: "Belum ada QR yang dipindai.",
                        fontSize = 12.sp,
                        color = if (qrValue != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (qrError != null) {
                        Text(text = qrError!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Selfie Section
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (todayContext?.policy?.requireSelfie == true) "Foto Selfie (Wajib)" else "Foto Selfie (Opsional)",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    modifier = Modifier.align(Alignment.Start),
                )
                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (capturedBitmap != null) {
                        Image(
                            bitmap = capturedBitmap!!.asImageBitmap(),
                            contentDescription = "Foto Selfie",
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text("Belum ada foto", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                if (cameraError != null) {
                    Text(
                        text = cameraError!!,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Button(onClick = {
                    val hasCameraPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasCameraPermission) {
                        cameraError = null
                        takePictureLauncher.launch(null)
                    } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    }
                }) {
                    Text(if (capturedBitmap == null) "Buka Kamera Selfie" else "Ambil Ulang Foto")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Action Buttons
        val canCheckin = todayContext?.dutyStatus == DutyStatus.OFF_DUTY
        val canCheckout = todayContext?.dutyStatus == DutyStatus.ON_DUTY

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    isSubmitting = true
                    val b64 = capturedBitmap?.toBase64()
                    val latToSend = currentLat ?: todayContext?.site?.lat
                    val lonToSend = currentLon ?: todayContext?.site?.lng
                    onSubmitAttendance("checkin", latToSend, lonToSend, b64, selectedMethod, qrValue)
                    isSubmitting = false
                },
                enabled = canCheckin && !isSubmitting && (selectedMethod != "qr" || !qrValue.isNullOrBlank()),
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            ) {
                Text("Absen Masuk", fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = {
                    isSubmitting = true
                    val b64 = capturedBitmap?.toBase64()
                    val latToSend = currentLat ?: todayContext?.site?.lat
                    val lonToSend = currentLon ?: todayContext?.site?.lng
                    onSubmitAttendance("checkout", latToSend, lonToSend, b64, selectedMethod, qrValue)
                    isSubmitting = false
                },
                enabled = canCheckout && !isSubmitting && (selectedMethod != "qr" || !qrValue.isNullOrBlank()),
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
            ) {
                Text("Absen Pulang", fontWeight = FontWeight.Bold)
            }
        }

        if (latestReceipt != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Bukti Presensi", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("ID Tanda Terima: ${latestReceipt.receiptId}", fontSize = 12.sp)
                    Text("Aksi: ${latestReceipt.action.uppercase()}", fontSize = 12.sp)
                    Text("Waktu Server: ${latestReceipt.occurredAt}", fontSize = 12.sp)
                    Text("Pesan: ${latestReceipt.message}", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

private fun Bitmap.toBase64(): String {
    val outputStream = ByteArrayOutputStream()
    compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
    val byteArray = outputStream.toByteArray()
    return Base64.encodeToString(byteArray, Base64.NO_WRAP)
}
