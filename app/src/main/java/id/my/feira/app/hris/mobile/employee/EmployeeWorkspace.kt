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
fun EmployeeWorkspace(snapshot: BootstrapSnapshot, attendance: @Composable (List<String>, (String) -> Unit) -> Unit) {
    val context = LocalContext.current.applicationContext
    val runtime = remember { MobileRuntime.from(context) }
    val scope = rememberCoroutineScope()
    val account = snapshot.accountReference
    val tabs = buildList {
        add("Presensi"); add("Antrean"); add("Jadwal")
        if (snapshot.capabilities["leave"]?.enabled == true) add("Izin")
        if (snapshot.capabilities["regularizations"]?.enabled == true) add("Koreksi")
        if (snapshot.capabilities["notifications"]?.enabled == true) add("Notifikasi")
        if (snapshot.capabilities["payslips"]?.enabled == true) add("Gaji")
    }
    var tab by remember { mutableStateOf("Presensi") }
    var data by remember { mutableStateOf(JSONObject()) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var cursor by remember { mutableStateOf<String?>(null) }
    var payslipDetail by remember { mutableStateOf<JSONObject?>(null) }
    val path = when (tab) { "Izin" -> "/leave/requests"; "Koreksi" -> "/regularizations"; "Notifikasi" -> "/notifications"; "Gaji" -> "/payroll/payslips"; else -> "/schedule" }

    fun refresh(more: Boolean = false) {
        if (busy) return
        busy = true
        scope.launch {
            val suffix = if (more && cursor != null) "?cursor=$cursor" else ""
            val response = withContext(Dispatchers.IO) {
                runtime.auth.authorized(account) { runtime.api.employeeRequest("GET", path + suffix, null, it.accessToken, it.deviceSessionId) }
            }
            when (response) {
                is MobileResult.Success -> {
                    if (more) {
                        val merged = JSONArray()
                        val old = data.optJSONArray("items") ?: JSONArray()
                        val next = response.value.optJSONArray("items") ?: JSONArray()
                        for (i in 0 until old.length()) merged.put(old.get(i))
                        for (i in 0 until next.length()) merged.put(next.get(i))
                        data = JSONObject(response.value.toString()).put("items", merged)
                    } else data = response.value
                    cursor = response.value.optString("next_cursor").takeIf { it.isNotBlank() && it != "null" }
                    withContext(Dispatchers.IO) { runtime.features.save(account, "list:$tab", data.toString()) }
                    message = null
                }
                is MobileResult.Failure -> message = response.error.message + " Daftar tersimpan mungkin belum terbaru."
            }
            busy = false
        }
    }

    LaunchedEffect(tab) {
        data = JSONObject(); cursor = null; message = null; payslipDetail = null
        if (tab !in setOf("Presensi", "Antrean")) {
            val cached = withContext(Dispatchers.IO) { runtime.features.load(account, "list:$tab") }
            data = cached?.let { runCatching { JSONObject(it) }.getOrNull() } ?: JSONObject()
            refresh()
        }
    }
    Column(Modifier.fillMaxSize()) {
        if (tab != "Presensi") PrimaryScrollableTabRow(selectedTabIndex = tabs.indexOf(tab).coerceAtLeast(0), edgePadding = 0.dp) {
            tabs.forEach { label -> Tab(selected = tab == label, onClick = { if (!busy) tab = label }, text = { Text(label) }) }
        }
        when (tab) {
            "Presensi" -> Box(Modifier.weight(1f)) { attendance(tabs) { destination ->
                if (!busy && destination in tabs) tab = destination
            } }
            "Antrean" -> OutboxView(account, runtime)
            else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (tab in setOf("Izin", "Koreksi")) key(tab, account) {
                    RequestForm(tab, path, account, runtime) { refresh() }
                    HorizontalDivider()
                    Text("Riwayat pengajuan", style = MaterialTheme.typography.titleMedium)
                }
                Button(onClick = { refresh() }, enabled = !busy) { Text(if (busy) "Memuat..." else "Perbarui") }
                message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (tab == "Gaji") Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.medium) {
                    Text("Data rahasia • Slip hanya ditampilkan di aplikasi.", color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(12.dp))
                }
                payslipDetail?.let { slip ->
                    ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Slip ${slip.optString("period")}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        val amounts = slip.optJSONObject("amounts") ?: JSONObject()
                        Text("Gaji pokok: ${rupiah(amounts.optDouble("base_salary"))}")
                        Text("Bruto: ${rupiah(amounts.optDouble("gross_salary"))}")
                        Text("Tunjangan: ${rupiah(amounts.optDouble("allowances"))}")
                        Text("Potongan: ${rupiah(amounts.optDouble("deductions"))}")
                        Text("Gaji bersih: ${rupiah(amounts.optDouble("net_salary"))}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.secondary)
                        val attendanceSummary = slip.optJSONObject("attendance") ?: JSONObject()
                        Text("Kehadiran ${attendanceSummary.optInt("attendance_days")}/${attendanceSummary.optInt("working_days")} hari • Izin ${attendanceSummary.optInt("leave_days")} • Terlambat ${attendanceSummary.optInt("late_days")} • Absen ${attendanceSummary.optInt("absent_days")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { payslipDetail = null }) { Text("Tutup detail") }
                    } }
                }
                val items = data.optJSONArray("items") ?: JSONArray()
                if (items.length() == 0 && !busy) Text("Belum ada data.")
                for (i in 0 until items.length()) {
                    val row = items.getJSONObject(i)
                    ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { when (tab) {
                        "Jadwal" -> Text("${row.optString("date")} • ${row.optString("shift_name", "Belum ada shift")} • ${if (row.optBoolean("off_day")) "Libur" else if (row.optBoolean("ready")) "Siap" else "Belum siap"}")
                        "Notifikasi" -> Column {
                            Text(row.optString("title"), style = MaterialTheme.typography.titleSmall)
                            Text(row.optString("message"))
                            if (!row.optBoolean("is_read")) TextButton(onClick = {
                                busy = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { runtime.auth.authorized(account) {
                                        runtime.api.employeeRequest("POST", "/notifications/${row.getLong("id")}/ack", JSONObject(), it.accessToken, it.deviceSessionId)
                                    } }
                                    busy = false
                                    if (result is MobileResult.Success) refresh() else message = (result as MobileResult.Failure).error.message
                                }
                            }, enabled = !busy) { Text("Tandai dibaca") }
                        }
                        "Gaji" -> Column {
                            Text("Periode ${row.optString("period")}", style = MaterialTheme.typography.titleSmall)
                            Text("Dipublikasikan ${row.optString("published_at")}")
                            Text("Gaji bersih ${rupiah(row.optJSONObject("amounts")?.optDouble("net_salary") ?: 0.0)}")
                            TextButton(onClick = {
                                busy = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { runtime.auth.authorized(account) {
                                        runtime.api.employeeRequest("GET", "/payroll/payslips/${row.optString("reference")}", null, it.accessToken, it.deviceSessionId)
                                    } }
                                    busy = false
                                    if (result is MobileResult.Success) payslipDetail = result.value else message = (result as MobileResult.Failure).error.message
                                }
                            }, enabled = !busy) { Text("Lihat slip") }
                        }
                        else -> Column {
                            Text("#${row.optLong("id")} • ${statusLabel(row.optString("status"))}", style = MaterialTheme.typography.titleSmall)
                            Text(if (tab == "Izin") "${row.optString("date_from")} – ${row.optString("date_to")}" else row.optString("work_date"))
                            Text(row.optString("reason"))
                        }
                    } } }
                }
                if (cursor != null) TextButton(onClick = { refresh(true) }, enabled = !busy) { Text("Muat berikutnya") }
            }
        }
    }
}

private fun statusLabel(status: String): String = when (status.uppercase()) {
    "APPROVED" -> "Disetujui"; "REJECTED" -> "Ditolak"; "PENDING" -> "Menunggu persetujuan"; "DRAFT" -> "Draft"; "CANCELLED" -> "Dibatalkan"; else -> status
}

private fun rupiah(value: Double): String = "Rp " + java.text.NumberFormat.getNumberInstance(java.util.Locale("id", "ID")).format(value)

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
    val choices = if (tab == "Izin") linkedMapOf("izin" to "Izin", "annual" to "Cuti tahunan", "sakit" to "Sakit", "special" to "Cuti khusus", "unpaid" to "Tanpa upah")
        else linkedMapOf("missing_checkin" to "Lupa masuk", "missing_checkout" to "Lupa pulang", "update_checkin" to "Koreksi masuk", "update_checkout" to "Koreksi pulang")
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
