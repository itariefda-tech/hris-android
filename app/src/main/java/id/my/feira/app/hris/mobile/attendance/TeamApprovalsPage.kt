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
import androidx.compose.material3.TextButton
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
internal fun TeamApprovalsPage(accountReference: String) {
    val runtime = MobileRuntime.from(LocalContext.current.applicationContext)
    val scope = rememberCoroutineScope()
    var tasks by remember { mutableStateOf(JSONArray()) }
    var detail by remember { mutableStateOf<JSONObject?>(null) }
    var candidates by remember { mutableStateOf(JSONArray()) }
    var selectedCandidate by remember { mutableStateOf<JSONObject?>(null) }
    var candidateMenu by remember { mutableStateOf(false) }
    var consentMethod by remember { mutableStateOf("phone") }
    var consentNote by remember { mutableStateOf("") }
    var rejectNote by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }

    fun loadInbox() {
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.employeeRequest(
                        "GET", "/employee/team-approvals", null,
                        it.accessToken, it.deviceSessionId,
                    )
                }
            }
            when (result) {
                is MobileResult.Success -> {
                    tasks = result.value.optJSONArray("items") ?: JSONArray()
                    online = true
                    message = null
                    withContext(Dispatchers.IO) {
                        runtime.features.save(accountReference, "team-approvals:inbox", tasks.toString())
                    }
                }
                is MobileResult.Failure -> {
                    tasks = withContext(Dispatchers.IO) {
                        runtime.features.load(accountReference, "team-approvals:inbox")
                            ?.let { runCatching { JSONArray(it) }.getOrNull() }
                    } ?: JSONArray()
                    online = false
                    message = if (tasks.length() > 0) {
                        "Offline: menampilkan cache. Keputusan dinonaktifkan."
                    } else result.error.message
                }
            }
            busy = false
        }
    }

    fun openTask(linkKey: String) {
        busy = true
        selectedCandidate = null
        candidates = JSONArray()
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.employeeRequest(
                        "GET", "/employee/team-approvals/$linkKey", null,
                        it.accessToken, it.deviceSessionId,
                    )
                }
            }
            if (result is MobileResult.Success) {
                detail = result.value.optJSONObject("link")
                online = true
                val link = detail
                if (!link?.optString("case_key").isNullOrBlank()) {
                    val preview = withContext(Dispatchers.IO) {
                        runtime.auth.authorized(accountReference) {
                            runtime.api.employeeRequest(
                                "GET", "/employee/team-approvals/$linkKey/candidates", null,
                                it.accessToken, it.deviceSessionId,
                            )
                        }
                    }
                    if (preview is MobileResult.Success) {
                        candidates = preview.value.optJSONArray("candidates") ?: JSONArray()
                    } else {
                        message = (preview as MobileResult.Failure).error.message
                    }
                }
            } else {
                online = false
                message = (result as MobileResult.Failure).error.message
            }
            busy = false
        }
    }

    fun decide(action: String) {
        val link = detail ?: return
        val linkKey = link.optString("link_key")
        val body = JSONObject()
            .put("action", action)
            .put("expected_link_revision", link.optInt("revision"))
            .put("expected_routing_revision", link.optInt("routing_revision"))
            .put("request_key", UUID.randomUUID().toString())
        if (action == "APPROVE_WITH_REPLACEMENT") {
            val candidate = selectedCandidate ?: return
            body.put("candidate_key", candidate.optString("candidate_key"))
                .put("freshness_token", candidate.optString("freshness_token"))
                .put("consent_method", consentMethod)
                .put("consent_note", consentNote.trim())
        }
        if (action == "REJECT") {
            body.put("reason_code", "DANRU_REJECTED_ABSENCE")
                .put("reason_note", rejectNote.trim())
        }
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) {
                    runtime.api.employeeRequest(
                        "POST", "/employee/team-approvals/$linkKey/decision", body,
                        it.accessToken, it.deviceSessionId,
                    )
                }
            }
            if (result is MobileResult.Success) {
                detail = null
                selectedCandidate = null
                consentNote = ""
                rejectNote = ""
                message = "Keputusan DANRU tersimpan."
                loadInbox()
            } else {
                val error = (result as MobileResult.Failure).error
                message = error.message
                if (!error.retryable) openTask(linkKey) else busy = false
            }
        }
    }

    LaunchedEffect(accountReference) { loadInbox() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Persetujuan Tim", style = MaterialTheme.typography.headlineSmall)
        Text("Tinjau izin tidak hadir, atur pengganti, lalu simpan keputusan sebagai DANRU.")
        message?.let {
            Surface(
                color = if (online) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.medium,
            ) { Text(it, Modifier.padding(12.dp)) }
        }
        OutlinedButton(onClick = { loadInbox() }, enabled = !busy) {
            Text(if (busy) "Memuat…" else "Muat ulang")
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (!busy && tasks.length() == 0) Text("Tidak ada izin anggota regu yang perlu ditangani.")
        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Izin tidak hadir", style = MaterialTheme.typography.titleMedium)
                    Text("Tanggal tugas: ${task.optString("duty_date")}")
                    Text(if (task.optString("case_key").isBlank()) "Pengganti tidak diperlukan" else "Pengganti perlu dipilih")
                    TextButton(
                        onClick = { openTask(task.optString("link_key")) },
                        enabled = online && !busy,
                    ) { Text("Tinjau") }
                }
            }
        }
        detail?.let { link ->
            val coverageRequired = link.optString("case_key").isNotBlank()
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Keputusan DANRU", style = MaterialTheme.typography.titleLarge)
                    Text("Tanggal tugas: ${link.optString("duty_date")}")
                    Text("Status: ${link.optString("status")}")
                    if (coverageRequired) {
                        Text("Pilih pengganti yang sudah dinyatakan eligible oleh server.")
                        OutlinedButton(
                            onClick = { candidateMenu = true },
                            enabled = online && !busy && candidates.length() > 0,
                        ) {
                            Text(selectedCandidate?.optJSONObject("display")?.optString("name") ?: "Pilih pengganti")
                        }
                        DropdownMenu(
                            expanded = candidateMenu,
                            onDismissRequest = { candidateMenu = false },
                        ) {
                            for (index in 0 until candidates.length()) {
                                val candidate = candidates.optJSONObject(index) ?: continue
                                val display = candidate.optJSONObject("display")
                                DropdownMenuItem(
                                    text = { Text(display?.optString("name") ?: "Kandidat") },
                                    onClick = {
                                        selectedCandidate = candidate
                                        candidateMenu = false
                                    },
                                    enabled = candidate.optBoolean("eligible_by_evaluated_rules"),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("phone" to "Telepon", "chat" to "Chat", "in_person" to "Tatap muka").forEach { (key, label) ->
                                OutlinedButton(
                                    onClick = { consentMethod = key },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(if (consentMethod == key) "✓ $label" else label)
                                }
                            }
                        }
                        OutlinedTextField(
                            value = consentNote,
                            onValueChange = { if (it.length <= 300) consentNote = it },
                            label = { Text("Catatan kesediaan pengganti") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = { decide("APPROVE_WITH_REPLACEMENT") },
                            enabled = online && !busy && selectedCandidate != null && consentNote.isNotBlank(),
                        ) { Text("Setujui dan tetapkan pengganti") }
                    } else {
                        Button(
                            onClick = { decide("APPROVE_NO_COVERAGE") },
                            enabled = online && !busy,
                        ) { Text("Setujui izin") }
                    }
                    OutlinedTextField(
                        value = rejectNote,
                        onValueChange = { if (it.length <= 500) rejectNote = it },
                        label = { Text("Alasan penolakan") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { decide("REJECT") },
                        enabled = online && !busy && rejectNote.isNotBlank(),
                    ) { Text("Tolak izin") }
                }
            }
        }
    }
}
