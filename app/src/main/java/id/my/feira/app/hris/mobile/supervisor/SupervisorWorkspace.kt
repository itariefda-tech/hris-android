package id.my.feira.app.hris.mobile.supervisor

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.my.feira.app.hris.mobile.auth.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Composable
fun SupervisorWorkspace(snapshot: BootstrapSnapshot, onLogout: () -> Unit) {
    val runtime = MobileRuntime.from(androidx.compose.ui.platform.LocalContext.current)
    val scope = rememberCoroutineScope()
    val account = snapshot.accountReference
    var tab by remember { mutableStateOf("Inbox") }
    var tasks by remember { mutableStateOf(JSONArray()) }
    var detail by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var decision by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }

    fun load() {
        busy = true
        detail = null
        scope.launch {
            val path = if (tab == "Riwayat") "/supervisor/approvals/history" else "/supervisor/approvals"
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(account) {
                    runtime.api.employeeRequest("GET", path, null, it.accessToken, it.deviceSessionId)
                }
            }
            when (result) {
                is MobileResult.Success -> {
                    tasks = result.value.optJSONArray("tasks") ?: JSONArray()
                    online = true
                    withContext(Dispatchers.IO) { runtime.features.save(account, "supervisor:$tab", tasks.toString()) }
                    message = null
                }
                is MobileResult.Failure -> {
                    tasks = withContext(Dispatchers.IO) {
                        runtime.features.load(account, "supervisor:$tab")?.let { runCatching { JSONArray(it) }.getOrNull() }
                    } ?: JSONArray()
                    online = false
                    message = if (tasks.length() > 0) "Offline: menampilkan cache. Keputusan dinonaktifkan." else result.error.message
                }
            }
            busy = false
        }
    }

    LaunchedEffect(tab) { load() }
    Column(Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column { Text("Persetujuan Supervisor", style = MaterialTheme.typography.headlineSmall); Text(snapshot.displayName) }
            TextButton(onClick = onLogout) { Text("Keluar") }
        }
        PrimaryTabRow(selectedTabIndex = if (tab == "Inbox") 0 else 1) {
            listOf("Inbox", "Riwayat").forEach { value ->
                Tab(selected = tab == value, onClick = { tab = value }, text = { Text(value) })
            }
        }
        message?.let { Surface(color = if (online) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
            Text(it, color = if (online) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
        } }
        Button(onClick = { load() }, enabled = !busy) { Text(if (busy) "Memuat…" else "Muat ulang") }
        if (tasks.length() == 0 && !busy) Text(if (tab == "Inbox") "Tidak ada tugas yang ditugaskan kepada Anda." else "Belum ada riwayat keputusan.")
        for (index in 0 until tasks.length()) {
            val row = tasks.getJSONObject(index)
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(row.optString("label", "Persetujuan"), style = MaterialTheme.typography.titleMedium)
                    Text("${row.optString("date_from", row.optString("decided_at"))} ${row.optString("date_to").takeIf { it.isNotBlank() }?.let { "– $it" } ?: ""}")
                    Text(if (tab == "Inbox") "Status: ${row.optString("routing_status")}" else "Keputusan: ${row.optString("decision")}")
                    if (tab == "Inbox") TextButton(onClick = {
                        busy = true
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { runtime.auth.authorized(account) {
                                runtime.api.employeeRequest("GET", "/supervisor/approvals/${row.optString("task_key")}", null, it.accessToken, it.deviceSessionId)
                            } }
                            busy = false
                            if (result is MobileResult.Success) { detail = result.value; online = true }
                            else { online = false; message = (result as MobileResult.Failure).error.message }
                        }
                    }, enabled = !busy) { Text("Tinjau") }
                }
            }
        }
        detail?.let { task ->
            ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(task.optString("label"), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                Text("Periode: ${task.optString("date_from")} – ${task.optString("date_to")}")
                Text("Status: ${task.optString("domain_status")}")
                Text("Batas waktu: ${task.optString("due_at")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                task.optJSONObject("summary")?.let { summary ->
                    val parts = buildList {
                        summary.optString("request_kind").takeIf { it.isNotBlank() }?.let { add("Jenis: ${it.replace('_', ' ')}") }
                        summary.optString("mode").takeIf { it.isNotBlank() }?.let { add("Mode: ${it.replace('_', ' ')}") }
                        if (summary.has("replacement_selected")) add(if (summary.optBoolean("replacement_selected")) "Pengganti tersedia" else "Pengganti belum tersedia")
                    }
                    if (parts.isNotEmpty()) Text(parts.joinToString(" • "))
                }
                if (!task.optBoolean("action_available")) Text("Tugas sedang diblokir. Muat ulang setelah kendala diselesaikan.", color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { decision = "APPROVE" }, enabled = online && task.optBoolean("action_available") && !busy) { Text("Setujui") }
                    OutlinedButton(onClick = { decision = "REJECT" }, enabled = online && task.optBoolean("action_available") && !busy) { Text("Tolak") }
                }
            } }
        }
    }
    decision?.let { selected ->
        AlertDialog(onDismissRequest = { if (!busy) decision = null }, title = { Text(if (selected == "APPROVE") "Setujui tugas?" else "Tolak tugas?") },
            text = { OutlinedTextField(note, { if (it.length <= 1000) note = it }, label = { Text(if (selected == "REJECT") "Alasan (wajib)" else "Catatan") }) },
            dismissButton = { TextButton(onClick = { decision = null }, enabled = !busy) { Text("Batal") } },
            confirmButton = { Button(enabled = !busy && (selected != "REJECT" || note.isNotBlank()), onClick = {
                val task = detail ?: return@Button
                busy = true
                scope.launch {
                    val body = JSONObject().put("decision", selected)
                        .put("expected_routing_revision", task.optInt("routing_revision"))
                        .put("expected_domain_revision", task.optInt("domain_revision"))
                        .put("request_key", UUID.randomUUID().toString()).put("note", note.trim())
                    val result = withContext(Dispatchers.IO) { runtime.auth.authorized(account) {
                        runtime.api.employeeRequest("POST", "/supervisor/approvals/${task.optString("task_key")}/decision", body, it.accessToken, it.deviceSessionId)
                    } }
                    busy = false; decision = null; note = ""
                    if (result is MobileResult.Success) { detail = null; message = "Keputusan tersimpan."; load() }
                    else { message = (result as MobileResult.Failure).error.message; load() }
                }
            }) { Text("Kirim") } })
    }
}
