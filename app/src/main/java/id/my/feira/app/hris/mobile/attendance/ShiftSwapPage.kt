package id.my.feira.app.hris.mobile.attendance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Composable
internal fun ShiftSwapPage(accountReference: String) {
    val runtime = MobileRuntime.from(LocalContext.current.applicationContext)
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(JSONArray()) }
    var ownRosters by remember { mutableStateOf(JSONArray()) }
    var partnerRosters by remember { mutableStateOf(JSONArray()) }
    var approvals by remember { mutableStateOf(JSONArray()) }
    var selectedOwn by remember { mutableStateOf<JSONObject?>(null) }
    var selectedPartner by remember { mutableStateOf<JSONObject?>(null) }
    var ownMenu by remember { mutableStateOf(false) }
    var partnerMenu by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }

    fun request(method: String, path: String, body: JSONObject? = null, callback: (MobileResult<JSONObject>) -> Unit) {
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.employeeRequest(method, path, body, it.accessToken, it.deviceSessionId)
                }
            }
            callback(result)
            busy = false
        }
    }

    fun reload() {
        busy = true
        scope.launch {
            val results = withContext(Dispatchers.IO) {
                listOf(
                    runtime.auth.authorized(accountReference) { runtime.api.employeeRequest("GET", "/employee/shift-swaps/options", null, it.accessToken, it.deviceSessionId) },
                    runtime.auth.authorized(accountReference) { runtime.api.employeeRequest("GET", "/employee/shift-swaps", null, it.accessToken, it.deviceSessionId) },
                    runtime.auth.authorized(accountReference) { runtime.api.employeeRequest("GET", "/employee/team-shift-swaps", null, it.accessToken, it.deviceSessionId) },
                )
            }
            val options = results[0]
            val history = results[1]
            if (options is MobileResult.Success && history is MobileResult.Success) {
                ownRosters = options.value.optJSONArray("own_rosters") ?: JSONArray()
                partnerRosters = options.value.optJSONArray("partner_rosters") ?: JSONArray()
                items = history.value.optJSONArray("items") ?: JSONArray()
                approvals = (results[2] as? MobileResult.Success)?.value?.optJSONArray("items") ?: JSONArray()
                online = true
                message = null
            } else {
                online = false
                message = "Tukar Tugas memerlukan koneksi. Data dan keputusan tidak disimpan offline."
            }
            busy = false
        }
    }

    fun createRequest() {
        val own = selectedOwn ?: return
        val partner = selectedPartner ?: return
        request(
            "POST", "/employee/shift-swaps",
            JSONObject().put("requester_roster_id", own.optInt("id"))
                .put("partner_roster_id", partner.optInt("id"))
                .put("reason", reason.trim()),
        ) { result ->
            if (result is MobileResult.Success) {
                selectedOwn = null; selectedPartner = null; reason = ""
                message = "Pengajuan dikirim ke Employee pasangan."
                reload()
            } else message = (result as MobileResult.Failure).error.message
        }
    }

    fun participantAction(item: JSONObject, path: String, body: JSONObject = JSONObject()) {
        request("POST", "/employee/shift-swaps/${item.optString("swap_key")}/$path", body) { result ->
            message = if (result is MobileResult.Success) "Pengajuan diperbarui." else (result as MobileResult.Failure).error.message
            if (result is MobileResult.Success) reload()
        }
    }

    fun danruDecision(item: JSONObject, decision: String) {
        val approval = item.optJSONObject("approval")
        request(
            "POST", "/employee/team-shift-swaps/${item.optString("swap_key")}/decision",
            JSONObject().put("decision", decision)
                .put("expected_domain_revision", item.optInt("revision"))
                .put("expected_routing_revision", approval?.optInt("revision") ?: 0)
                .put("request_key", UUID.randomUUID().toString())
                .apply { if (decision == "REJECT") put("reason_code", "DANRU_REJECTED_SWAP") },
        ) { result ->
            message = if (result is MobileResult.Success) "Keputusan DANRU tersimpan." else (result as MobileResult.Failure).error.message
            if (result is MobileResult.Success) reload()
        }
    }

    LaunchedEffect(accountReference) { reload() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Tukar Tugas", style = MaterialTheme.typography.headlineSmall)
        Text("Pilih dua jadwal dalam Site yang sama. Pasangan menyetujui lebih dulu, lalu DANRU memutuskan. Batas normal 12 jam sebelum Shift paling awal.")
        message?.let {
            Surface(
                color = if (online) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.medium,
            ) { Text(it, Modifier.padding(12.dp)) }
        }
        OutlinedButton(onClick = { reload() }, enabled = !busy) { Text("Muat ulang") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

        ElevatedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Ajukan pertukaran", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onClick = { ownMenu = true }, enabled = online && !busy) {
                    Text(selectedOwn?.let { "${it.optString("roster_date")} · ${it.optString("shift_name")}" } ?: "Pilih jadwal saya")
                }
                DropdownMenu(expanded = ownMenu, onDismissRequest = { ownMenu = false }) {
                    for (index in 0 until ownRosters.length()) {
                        val row = ownRosters.optJSONObject(index) ?: continue
                        DropdownMenuItem(text = { Text("${row.optString("roster_date")} · ${row.optString("shift_name")}") }, onClick = { selectedOwn = row; ownMenu = false; selectedPartner = null })
                    }
                }
                OutlinedButton(onClick = { partnerMenu = true }, enabled = online && !busy && selectedOwn != null) {
                    Text(selectedPartner?.let { "${it.optString("employee_name")} · ${it.optString("roster_date")} · ${it.optString("shift_name")}" } ?: "Pilih jadwal pasangan")
                }
                DropdownMenu(expanded = partnerMenu, onDismissRequest = { partnerMenu = false }) {
                    for (index in 0 until partnerRosters.length()) {
                        val row = partnerRosters.optJSONObject(index) ?: continue
                        val sameSite = row.optInt("site_id") == selectedOwn?.optInt("site_id")
                        DropdownMenuItem(
                            text = { Text("${row.optString("employee_name")} · ${row.optString("roster_date")} · ${row.optString("shift_name")}") },
                            onClick = { selectedPartner = row; partnerMenu = false }, enabled = sameSite,
                        )
                    }
                }
                OutlinedTextField(reason, { if (it.length <= 1000) reason = it }, label = { Text("Alasan") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = { createRequest() }, enabled = online && !busy && selectedOwn != null && selectedPartner != null && reason.isNotBlank()) { Text("Kirim ke pasangan") }
            }
        }

        if (items.length() == 0 && !busy) Text("Belum ada riwayat pertukaran.")
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${item.optString("first_duty_date")} ↔ ${item.optString("second_duty_date")}", style = MaterialTheme.typography.titleMedium)
                    Text("Status: ${item.optString("status")}")
                    Text(item.optString("reason_note"))
                    if (item.optString("participant_role") == "PARTNER" && item.optString("status") == "PENDING_PARTNER") {
                        Button(onClick = { participantAction(item, "partner-decision", JSONObject().put("accept", true)) }, enabled = online && !busy) { Text("Setuju sebagai pasangan") }
                        OutlinedButton(onClick = { participantAction(item, "partner-decision", JSONObject().put("accept", false)) }, enabled = online && !busy) { Text("Tolak") }
                    }
                    if (item.optString("status") in setOf("PENDING_PARTNER", "PENDING_APPROVAL")) {
                        OutlinedButton(onClick = { participantAction(item, "cancel") }, enabled = online && !busy) { Text("Batalkan pengajuan") }
                    }
                    if (item.optString("status") == "APPLIED") Text("Jadwal telah berubah. Pengembalian harus melalui pengajuan baru.")
                }
            }
        }

        if (approvals.length() > 0) Text("Keputusan DANRU", style = MaterialTheme.typography.titleLarge)
        for (index in 0 until approvals.length()) {
            val item = approvals.optJSONObject(index) ?: continue
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${item.optString("first_duty_date")} ↔ ${item.optString("second_duty_date")}", style = MaterialTheme.typography.titleMedium)
                    Text(item.optString("reason_note"))
                    Button(onClick = { danruDecision(item, "APPROVE") }, enabled = online && !busy) { Text("Setujui dan terapkan atomik") }
                    OutlinedButton(onClick = { danruDecision(item, "REJECT") }, enabled = online && !busy) { Text("Tolak") }
                }
            }
        }
    }
}
