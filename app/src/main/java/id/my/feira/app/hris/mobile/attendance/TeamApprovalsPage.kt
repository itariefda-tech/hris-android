package id.my.feira.app.hris.mobile.attendance

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

@Composable
internal fun TeamApprovalsPage(accountReference: String, today: AttendanceTodayContext? = null) {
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

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Sub Header Bar for Team Approvals
        CoreTabSubHeaderBar(
            tag = "OTORITAS & PERSETUJUAN",
            title = "Persetujuan Tim & Regu",
            badgeText = "● Otoritas Danru",
            badgeColor = Color(0xFFA78BFA),
            badgeBgColor = Color(0xFF6D28D9).copy(alpha = 0.25f),
            infoIcon = AttendanceGlyph.Shield,
            infoText = "Tinjau Permohonan Regu",
            siteName = today?.site?.name?.takeIf { it.isNotBlank() } ?: "Kantor Pusat / Proyek",
        )

        // Decorated Header: Icon + Title (19sp) + Refresh Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFEDE9FE)),
                    contentAlignment = Alignment.Center
                ) {
                    AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(20.dp), Color(0xFF7C3AED))
                }
                Column {
                    Text(
                        "OPERASIONAL SITE",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF7C3AED),
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        "Persetujuan Tim",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AttendanceColors.Navy
                    )
                }
            }
            Surface(
                onClick = { if (!busy) loadInbox() },
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF5F3FF),
                border = BorderStroke(1.dp, Color(0xFFDDD6FE)),
                modifier = Modifier.height(34.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AttendanceIcon(AttendanceGlyph.Clock, Modifier.size(13.dp), Color(0xFF6D28D9))
                    Text("Muat Ulang", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6D28D9))
                }
            }
        }

        message?.let {
            Surface(
                color = if (online) Color(0xFFF0FDF4) else Color(0xFFFEF2F2),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, if (online) Color(0xFFBBF7D0) else Color(0xFFFECACA)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    it,
                    modifier = Modifier.padding(12.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (online) Color(0xFF15803D) else Color(0xFFB91C1C)
                )
            }
        }

        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

        // Danru Mandate Banner (Crisp, dignified, matching ShiftSwapPage)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFFEEF2FF),
            border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE0E7FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(17.dp), Color(0xFF3730A3))
                    }
                    Column {
                        Text(
                            "KOMANDAN REGU (DANRU)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF4338CA),
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            "Otoritas Persetujuan Izin Tim",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = AttendanceColors.Navy
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF3730A3)
                ) {
                    Text(
                        "DANRU AKTIF",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        }

        // Section Title
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Daftar Pengajuan Izin Regu",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AttendanceColors.Navy
            )
            if (tasks.length() > 0) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A))
                ) {
                    Text(
                        "${tasks.length()} Menunggu",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFB45309)
                    )
                }
            }
        }

        if (!busy && tasks.length() == 0 && detail == null) {
            OutlinedCard(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFF8FAFC)),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(28.dp).clip(CircleShape).background(Color(0xFFECFDF5)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✓", color = Color(0xFF059669), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Text(
                        "Tidak ada izin anggota regu yang perlu ditangani.",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        color = AttendanceColors.Muted
                    )
                }
            }
        }

        for (index in 0 until tasks.length()) {
            val task = tasks.optJSONObject(index) ?: continue
            val linkKey = task.optString("link_key")
            val isCurrentDetail = detail?.optString("link_key") == linkKey
            val dutyDate = task.optString("duty_date")
            val needsCoverage = task.optString("case_key").isNotBlank()

            OutlinedCard(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (isCurrentDetail) Color(0xFF7C3AED) else Color(0xFFE2E8F0)),
                colors = CardDefaults.outlinedCardColors(containerColor = if (isCurrentDetail) Color(0xFFFAF5FF) else Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFF3E8FD)),
                                contentAlignment = Alignment.Center
                            ) {
                                AttendanceIcon(AttendanceGlyph.Calendar, Modifier.size(15.dp), Color(0xFF7C3AED))
                            }
                            Text(
                                "Izin Tidak Hadir",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = AttendanceColors.Navy
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (needsCoverage) Color(0xFFFEF3C7) else Color(0xFFECFDF5)
                        ) {
                            Text(
                                if (needsCoverage) "PERLU PENGGANTI" else "TANPA PENGGANTI",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (needsCoverage) Color(0xFF92400E) else Color(0xFF047857)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFEEF2FF)
                    ) {
                        Text(
                            "Tanggal Dinas: $dutyDate",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF3730A3)
                        )
                    }

                    Button(
                        onClick = { openTask(linkKey) },
                        enabled = online && !busy,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCurrentDetail) Color(0xFF5B21B6) else Color(0xFF7C3AED)
                        ),
                        modifier = Modifier.fillMaxWidth().height(38.dp)
                    ) {
                        Text(
                            if (isCurrentDetail) "Sedang Ditinjau ▼" else "Tinjau & Beri Keputusan →",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        // Keputusan DANRU Detail / Action Card
        detail?.let { link ->
            val coverageRequired = link.optString("case_key").isNotBlank()
            OutlinedCard(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Header of Decision Form
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFEDE9FE)),
                                contentAlignment = Alignment.Center
                            ) {
                                AttendanceIcon(AttendanceGlyph.Shield, Modifier.size(16.dp), Color(0xFF7C3AED))
                            }
                            Column {
                                Text(
                                    "FORM KEPUTUSAN DANRU",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF7C3AED),
                                    letterSpacing = 0.5.sp
                                )
                                Text(
                                    "Otorisasi Izin Anggota Regu",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AttendanceColors.Navy
                                )
                            }
                        }
                        Surface(
                            onClick = { detail = null; selectedCandidate = null; consentNote = ""; rejectNote = "" },
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.height(28.dp)
                        ) {
                            Box(Modifier.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
                                Text("Tutup ×", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                            }
                        }
                    }

                    // Metadata row: Duty Date and Status
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFEEF2FF)
                        ) {
                            Text(
                                "Tanggal: ${link.optString("duty_date")}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF3730A3)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFFEF3C7)
                        ) {
                            Text(
                                link.optString("status"),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E)
                            )
                        }
                    }

                    if (coverageRequired) {
                        // Candidate Selector
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "PILIH KANDIDAT PENGGANTI ELIGIBLE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AttendanceColors.Muted,
                                letterSpacing = 0.5.sp
                            )
                            Surface(
                                onClick = { if (online && !busy && candidates.length() > 0) candidateMenu = true },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selectedCandidate != null) Color(0xFFF5F3FF) else Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, if (selectedCandidate != null) Color(0xFFC4B5FD) else Color(0xFFCBD5E1)),
                                modifier = Modifier.fillMaxWidth().height(42.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        selectedCandidate?.optJSONObject("display")?.optString("name")
                                            ?: if (candidates.length() == 0) "Tidak ada kandidat eligible tersedia" else "Pilih pengganti…",
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selectedCandidate != null) FontWeight.Bold else FontWeight.Normal,
                                        color = if (selectedCandidate != null) Color(0xFF5B21B6) else Color(0xFF64748B)
                                    )
                                    Text("▾", fontSize = 14.sp, color = Color(0xFF64748B))
                                }
                            }
                            DropdownMenu(
                                expanded = candidateMenu,
                                onDismissRequest = { candidateMenu = false },
                            ) {
                                for (index in 0 until candidates.length()) {
                                    val candidate = candidates.optJSONObject(index) ?: continue
                                    val display = candidate.optJSONObject("display")
                                    val eligible = candidate.optBoolean("eligible_by_evaluated_rules")
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    display?.optString("name") ?: "Kandidat",
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (eligible) FontWeight.Bold else FontWeight.Normal
                                                )
                                                if (eligible) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = Color(0xFFECFDF5)
                                                    ) {
                                                        Text(
                                                            "Eligible",
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                                            fontSize = 9.sp,
                                                            color = Color(0xFF059669),
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                        onClick = {
                                            selectedCandidate = candidate
                                            candidateMenu = false
                                        },
                                        enabled = eligible,
                                    )
                                }
                            }
                        }

                        // Consent Method Selection Pills
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "METODE KONFIRMASI KESEDIAAN",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AttendanceColors.Muted,
                                letterSpacing = 0.5.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("phone" to "Telepon", "chat" to "Chat", "in_person" to "Tatap Muka").forEach { (key, label) ->
                                    val isChosen = consentMethod == key
                                    Surface(
                                        onClick = { consentMethod = key },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isChosen) Color(0xFFEDE9FE) else Color(0xFFF8FAFC),
                                        border = BorderStroke(1.dp, if (isChosen) Color(0xFF7C3AED) else Color(0xFFCBD5E1)),
                                        modifier = Modifier.weight(1f).height(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                if (isChosen) "✓ $label" else label,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isChosen) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = if (isChosen) Color(0xFF6D28D9) else Color(0xFF475569)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Consent Note
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "CATATAN KESEDIAAN PENGGANTI",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = AttendanceColors.Muted,
                                letterSpacing = 0.5.sp
                            )
                            OutlinedTextField(
                                value = consentNote,
                                onValueChange = { if (it.length <= 300) consentNote = it },
                                placeholder = { Text("Tulis catatan konfirmasi kesediaan pengganti...", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Approval Button with Replacement
                        Button(
                            onClick = { decide("APPROVE_WITH_REPLACEMENT") },
                            enabled = online && !busy && selectedCandidate != null && consentNote.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            modifier = Modifier.fillMaxWidth().height(42.dp)
                        ) {
                            Text("Setujui & Tetapkan Pengganti ✓", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    } else {
                        // Approval Button without Coverage
                        Button(
                            onClick = { decide("APPROVE_NO_COVERAGE") },
                            enabled = online && !busy,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                            modifier = Modifier.fillMaxWidth().height(42.dp)
                        ) {
                            Text("Setujui Izin Tanpa Pengganti ✓", fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }

                    Spacer(Modifier.height(4.dp))

                    // Rejection section
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "ALASAN PENOLAKAN (JIKA DITOLAK)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AttendanceColors.Muted,
                            letterSpacing = 0.5.sp
                        )
                        OutlinedTextField(
                            value = rejectNote,
                            onValueChange = { if (it.length <= 500) rejectNote = it },
                            placeholder = { Text("Tulis alasan jika menolak permohonan izin...", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    OutlinedButton(
                        onClick = { decide("REJECT") },
                        enabled = online && !busy && rejectNote.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                        border = BorderStroke(1.dp, Color(0xFFFECACA)),
                        modifier = Modifier.fillMaxWidth().height(38.dp)
                    ) {
                        Text("Tolak Izin Anggota Regu", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
