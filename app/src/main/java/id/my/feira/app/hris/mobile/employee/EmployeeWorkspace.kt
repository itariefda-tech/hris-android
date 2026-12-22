package id.my.feira.app.hris.mobile.employee

import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.my.feira.app.hris.mobile.auth.*
import id.my.feira.app.hris.mobile.sync.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Composable
fun EmployeeWorkspace(
    snapshot: BootstrapSnapshot,
    attendance: @Composable (List<String>, Boolean, String?, Boolean, List<Pair<String, String>>, (String) -> Unit) -> Unit,
) {
    val leaveCapability = snapshot.capabilities["leave"]
    val leaveRequestEnabled = leaveCapability?.enabled == true
    val bulkRegularizationEnabled = snapshot.capabilities["bulk_regularization"]?.enabled == true ||
        snapshot.capabilities["attendance.bulk_regularization"]?.enabled == true

    val leaveDefinitions = listOf(
        "annual" to ("Cuti" to listOf("leave.annual", "leave_annual")),
        "sakit" to ("Sakit" to listOf("leave.sick", "leave_sick")),
        "izin" to ("Izin" to listOf("leave.permission", "leave_permission")),
        "special" to ("Izin Khusus" to listOf("leave.special", "leave_special")),
        "unpaid" to ("Cuti Tanpa Upah" to listOf("leave.unpaid", "leave_unpaid")),
    )
    val allowedLeaveTypes = buildList {
        for ((key, pair) in leaveDefinitions) {
            val (label, capKeys) = pair
            val isDisabled = capKeys.any { snapshot.capabilities[it]?.enabled == false }
            if (!isDisabled) {
                add(key to label)
            }
        }
    }

    val tabs = buildList {
        add("Presensi"); add("Antrean"); add("Jadwal")
        if (leaveRequestEnabled && allowedLeaveTypes.isNotEmpty()) add("Izin")
        if (snapshot.capabilities["overtime"]?.enabled != false) add("Lembur")
        if (snapshot.capabilities["regularizations"]?.enabled == true) add("Koreksi")
        if (snapshot.capabilities["notifications"]?.enabled == true) add("Notifikasi")
        if (snapshot.capabilities["payslips"]?.enabled == true) add("Gaji")
        if (snapshot.capabilities["shift_swaps"]?.enabled != false) add("Tukar Tugas")
        if (snapshot.capabilities["team_approvals"]?.enabled == true) add("Persetujuan Tim")
        if (snapshot.capabilities["patrol.guard_tour"]?.enabled == true ||
            snapshot.capabilities["patrol_guard_tour"]?.enabled == true) add("Guard Tour")
        if (snapshot.capabilities["patrol.ops"]?.enabled == true ||
            snapshot.capabilities["patrol_ops"]?.enabled == true) add("Patroli Ops")
        val hasComm = snapshot.capabilities["communication.chat"]?.enabled == true ||
            snapshot.capabilities["communication.announcement"]?.enabled == true ||
            snapshot.capabilities["communication.incident"]?.enabled == true
        if (hasComm) add("Komunikasi")
        add("Data record")
        add("Logistik")
        add("Report")
    }

    Box(Modifier.fillMaxSize()) {
        attendance(tabs, leaveRequestEnabled, leaveCapability?.reason, bulkRegularizationEnabled, allowedLeaveTypes) { destination ->
            // Navigasi ditangani terpadu di dalam AttendanceDashboard
        }
    }
}

private fun statusLabel(status: String): String = when (status.uppercase()) {
    "APPROVED" -> "Disetujui"; "REJECTED" -> "Ditolak"; "PENDING" -> "Menunggu persetujuan"; "DRAFT" -> "Draft"; "CANCELLED" -> "Dibatalkan"; else -> status
}

private fun rupiah(value: Double): String = "Rp " + java.text.NumberFormat.getNumberInstance(java.util.Locale.forLanguageTag("id-ID")).format(value)

@Composable
private fun RequestForm(tab: String, path: String, account: String, runtime: MobileRuntime, onSubmitted: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val key = "draft:$tab"
    fun blank() = JSONObject().put("client_event_id", UUID.randomUUID().toString())
        .put(if (tab == "Izin") "permission_type" else "regularization_type", if (tab == "Izin") "izin" else "missing_checkin")
    var form by remember { mutableStateOf(runtime.features.load(account, key)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: blank()) }
    var busy by remember { mutableStateOf(false) }
    var uncertain by remember { mutableStateOf(form.optBoolean("_attempted")) }
    var message by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    val typeKey = if (tab == "Izin") "permission_type" else "regularization_type"
    val choices = if (tab == "Izin") linkedMapOf("izin" to "Izin", "annual" to "Cuti", "sakit" to "Sakit", "special" to "Cuti khusus", "unpaid" to "Tanpa upah")
        else linkedMapOf("missing_checkin" to "Error-In", "missing_checkout" to "Error-Out", "update_checkin" to "Correct-In", "update_checkout" to "Correct-Out")
    fun edit(field: String, value: String) {
        val updated = JSONObject(form.toString()).put(field, value)
        try {
            runtime.features.save(account, key, updated.toString())
            form = updated
        } catch (_: Exception) { message = "Draft belum tersimpan. Periksa ruang penyimpanan." }
    }
    val attachment = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                val encoded = withContext(Dispatchers.IO) {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val output = java.io.ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (output.size() <= 2 * 1024 * 1024) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray() } ?: error("Lampiran tidak dapat dibuka.")
                    require(bytes.size <= 2 * 1024 * 1024) { "Lampiran maksimal 2 MB." }
                    val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                    "data:$mime;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
                }
                edit("attachment_base64", encoded)
            } catch (failure: Exception) { message = failure.message ?: "Lampiran tidak dapat dibaca." }
            busy = false
        }
    }
    Text("Ajukan $tab", style = MaterialTheme.typography.titleMedium)
    Text("Draft disimpan terenkripsi di perangkat. Pengiriman memerlukan koneksi; persetujuan mengikuti HRIS.")
    Box {
        OutlinedButton(onClick = { menu = true }, enabled = !busy && !uncertain) { Text(choices[form.optString(typeKey)] ?: "Jenis pengajuan") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            choices.forEach { (value, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { edit(typeKey, value); menu = false }) }
        }
    }
    val fields = if (tab == "Izin") listOf("date_from" to "Tanggal mulai (YYYY-MM-DD)", "date_to" to "Tanggal selesai (YYYY-MM-DD)", "reason" to "Alasan")
        else listOf("date" to "Tanggal (YYYY-MM-DD)", "time" to "Jam (HH:mm)", "reason" to "Alasan")
    fields.forEach { (field, label) -> OutlinedTextField(form.optString(field), { if (it.length <= 2000) edit(field, it) },
        label = { Text(label) }, enabled = !busy && !uncertain, modifier = Modifier.fillMaxWidth()) }
    if (tab == "Izin") {
        OutlinedButton(onClick = { attachment.launch(arrayOf("image/jpeg", "image/png", "application/pdf")) }, enabled = !busy && !uncertain) {
            Text(if (form.has("attachment_base64")) "Ganti lampiran (maks. 2 MB)" else "Tambah lampiran (maks. 2 MB)")
        }
    }
    message?.let { Text(it) }
    Button(enabled = !busy, onClick = {
        if (fields.any { form.optString(it.first).isBlank() }) { message = "Lengkapi tanggal, jam bila diperlukan, dan alasan."; return@Button }
        busy = true
        uncertain = true
        form = JSONObject(form.toString()).put("_attempted", true)
        scope.launch {
            val body = JSONObject(form.toString()).apply { remove("_attempted") }
            val result = withContext(Dispatchers.IO) {
                runtime.features.save(account, key, form.toString())
                runtime.auth.authorized(account) { runtime.api.employeeRequest("POST", path, body, it.accessToken, it.deviceSessionId) }
            }
            when (result) {
                is MobileResult.Success -> {
                    form = blank(); uncertain = false
                    withContext(Dispatchers.IO) { runtime.features.save(account, key, form.toString()) }
                    message = "Pengajuan #${result.value.optLong("id")} tersimpan di server."
                    onSubmitted()
                }
                is MobileResult.Failure -> {
                    message = result.error.message
                    if (!result.error.retryable && result.error.code in setOf("VALIDATION_FAILED", "IDEMPOTENCY_CONFLICT", "FORBIDDEN")) {
                        uncertain = false
                        form = JSONObject(form.toString()).apply { remove("_attempted"); put("client_event_id", UUID.randomUUID().toString()) }
                        withContext(Dispatchers.IO) { runtime.features.save(account, key, form.toString()) }
                    } else message += " Coba kirim lagi dengan ID yang sama; jangan buat pengajuan baru."
                }
            }
            busy = false
        }
    }) { Text(if (busy) "Mengirim..." else if (uncertain) "Periksa / kirim ulang" else "Kirim pengajuan") }
}

@Composable
private fun OutboxView(account: String, runtime: MobileRuntime) {
    val context = LocalContext.current.applicationContext
    var rows by remember { mutableStateOf(emptyList<Pair<OutboxEventEntity, String>>()) }
    LaunchedEffect(account) {
        while (true) {
            rows = withContext(Dispatchers.IO) {
                val repository = OutboxRepository.from(context)
                repository.recent(account).map { row -> row to runCatching {
                    repository.decoded(row).optJSONObject("result")?.optString("message").orEmpty()
                }.getOrDefault("") }
            }
            delay(2000)
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Antrean presensi", style = MaterialTheme.typography.titleMedium)
        Text("Pengiriman otomatis saat koneksi tersedia. Hanya status Diterima server menjadi bukti presensi. Batas waktu offline mengikuti server; QR tetap divalidasi saat diterima.")
        Button(onClick = { OutboxWorkScheduler(context).enqueue(account) }) { Text("Coba sinkronkan") }
        if (rows.isEmpty()) Text("Tidak ada antrean.")
        rows.forEach { (row, message) ->
            Text("${if (row.operationType.endsWith("checkin")) "Masuk" else "Pulang"} • ${when (row.state) {
                OutboxState.SYNCED -> "Diterima server"; OutboxState.REJECTED -> "Ditolak"; OutboxState.CONFLICT -> "Konflik"; OutboxState.EXPIRED -> "Kedaluwarsa — ajukan koreksi"
                OutboxState.SYNCING -> "Mengirim"; else -> "Menunggu koneksi / kirim ulang"
            }}")
            if (message.isNotBlank()) Text(message)
            HorizontalDivider()
        }
    }
}
