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
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.OutlinedCard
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
internal fun ShiftSwapPage(accountReference: String) {
    val runtime = MobileRuntime.from(LocalContext.current.applicationContext)
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(JSONArray()) }
    var ownRosters by remember { mutableStateOf(JSONArray()) }
    var partnerRosters by remember { mutableStateOf(JSONArray()) }
    var approvals by remember { mutableStateOf(JSONArray()) }
    var isDanru by remember { mutableStateOf(false) }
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
            val teamSwapRes = results[2]
            if (options is MobileResult.Success && history is MobileResult.Success) {
                ownRosters = options.value.optJSONArray("own_rosters") ?: JSONArray()
                partnerRosters = options.value.optJSONArray("partner_rosters") ?: JSONArray()
                items = history.value.optJSONArray("items") ?: JSONArray()
                isDanru = (teamSwapRes is MobileResult.Success)
                approvals = (teamSwapRes as? MobileResult.Success)?.value?.optJSONArray("items") ?: JSONArray()
                online = true
                message = null
            } else {
                online = false
                message = "Tukar Jaga memerlukan koneksi server."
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
                message = "Pengajuan berhasil dikirim ke pasangan."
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

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                        "Tukar Jaga",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AttendanceColors.Navy
                    )
                }
            }
            Surface(
                onClick = { if (!busy) reload() },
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

        // Danru Mandate Banner (Crisp, dignified, no verbose paragraphs)
        if (isDanru) {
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
                                "Otoritas Persetujuan Tukar Jaga",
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

            // Danru Decisions Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Persetujuan Anggota Regu",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AttendanceColors.Navy
                )
                if (approvals.length() > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFEF3C7),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A))
                    ) {
                        Text(
                            "${approvals.length()} Menunggu",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFB45309)
                        )
                    }
                }
            }

            if (approvals.length() > 0) {
                for (index in 0 until approvals.length()) {
                    val item = approvals.optJSONObject(index) ?: continue
                    OutlinedCard(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                        colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFFBFBFE)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFEEF2FF)
                                    ) {
                                        Text(
                                            item.optString("first_duty_date"),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF3730A3)
                                        )
                                    }
                                    Text("⇄", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF6D28D9))
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFEDE9FE)
                                    ) {
                                        Text(
                                            item.optString("second_duty_date"),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF5B21B6)
                                        )
                                    }
                                }
                                Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFFEF3C7)) {
                                    Text(
                                        "MENUNGGU DANRU",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF92400E)
                                    )
                                }
                            }
                            val reasonNote = item.optString("reason_note").trim()
                            if (reasonNote.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF1F5F9),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "Alasan: $reasonNote",
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        fontSize = 11.5.sp,
                                        color = Color(0xFF334155)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { danruDecision(item, "APPROVE") },
                                    enabled = online && !busy,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                    modifier = Modifier.weight(1f).height(38.dp)
                                ) {
                                    Text("Setujui Permohonan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { danruDecision(item, "REJECT") },
                                    enabled = online && !busy,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                                    modifier = Modifier.height(38.dp)
                                ) {
                                    Text("Tolak", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            } else {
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
                        Text("Semua permohonan anggota regu telah diproses.", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = AttendanceColors.Muted)
                    }
                }
            }
        }

        // Ajukan Pertukaran Form (Clean, decorated, no verbose paragraphs)
        OutlinedCard(
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        if (isDanru) "Ajukan Pertukaran Pribadi" else "Form Pengajuan Tukar Jaga",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = AttendanceColors.Navy
                    )
                }

                // Selector 1: Jadwal Saya
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("JADWAL DINAS SAYA", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Muted, letterSpacing = 0.5.sp)
                    Surface(
                        onClick = { if (online && !busy) ownMenu = true },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedOwn != null) Color(0xFFF5F3FF) else Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, if (selectedOwn != null) Color(0xFFC4B5FD) else Color(0xFFCBD5E1)),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                selectedOwn?.let { "${it.optString("roster_date")} · ${it.optString("shift_name")}" } ?: "Pilih jadwal dinas saya…",
                                fontSize = 12.5.sp,
                                fontWeight = if (selectedOwn != null) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedOwn != null) Color(0xFF5B21B6) else Color(0xFF64748B)
                            )
                            Text("▾", fontSize = 14.sp, color = Color(0xFF64748B))
                        }
                    }
                    DropdownMenu(expanded = ownMenu, onDismissRequest = { ownMenu = false }) {
                        for (index in 0 until ownRosters.length()) {
                            val row = ownRosters.optJSONObject(index) ?: continue
                            DropdownMenuItem(
                                text = { Text("${row.optString("roster_date")} · ${row.optString("shift_name")}", fontSize = 12.5.sp) },
                                onClick = { selectedOwn = row; ownMenu = false; selectedPartner = null }
                            )
                        }
                    }
                }

                // Selector 2: Jadwal Pasangan
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("JADWAL REKAN SATU SITE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Muted, letterSpacing = 0.5.sp)
                    Surface(
                        onClick = { if (online && !busy && selectedOwn != null) partnerMenu = true },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedPartner != null) Color(0xFFF5F3FF) else Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, if (selectedPartner != null) Color(0xFFC4B5FD) else Color(0xFFCBD5E1)),
                        modifier = Modifier.fillMaxWidth().height(42.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                selectedPartner?.let { "${it.optString("employee_name")} · ${it.optString("roster_date")} · ${it.optString("shift_name")}" }
                                    ?: if (selectedOwn == null) "Pilih jadwal dinas Anda terlebih dahulu" else "Pilih jadwal rekan pasangan…",
                                fontSize = 12.5.sp,
                                fontWeight = if (selectedPartner != null) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedPartner != null) Color(0xFF5B21B6) else Color(0xFF64748B)
                            )
                            Text("▾", fontSize = 14.sp, color = Color(0xFF64748B))
                        }
                    }
                    DropdownMenu(expanded = partnerMenu, onDismissRequest = { partnerMenu = false }) {
                        for (index in 0 until partnerRosters.length()) {
                            val row = partnerRosters.optJSONObject(index) ?: continue
                            val sameSite = row.optInt("site_id") == selectedOwn?.optInt("site_id")
                            DropdownMenuItem(
                                text = { Text("${row.optString("employee_name")} · ${row.optString("roster_date")} · ${row.optString("shift_name")}", fontSize = 12.5.sp) },
                                onClick = { selectedPartner = row; partnerMenu = false },
                                enabled = sameSite
                            )
                        }
                    }
                }

                // Alasan
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("ALASAN TUKAR JAGA", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = AttendanceColors.Muted, letterSpacing = 0.5.sp)
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { if (it.length <= 1000) reason = it },
                        placeholder = { Text("Tulis alasan pengajuan tukar dinas...", fontSize = 12.sp, color = Color(0xFF94A3B8)) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = { createRequest() },
                    enabled = online && !busy && selectedOwn != null && selectedPartner != null && reason.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text("Kirim Pengajuan ke Pasangan →", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // Riwayat Pengajuan Tukar Jaga
        Text(
            "Riwayat Pengajuan Tukar Jaga",
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = AttendanceColors.Navy
        )

        if (items.length() == 0 && !busy) {
            OutlinedCard(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFF8FAFC)),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (isDanru) "Belum ada riwayat pertukaran pribadi Anda." else "Belum ada riwayat pertukaran.",
                        fontSize = 12.5.sp,
                        color = AttendanceColors.Muted
                    )
                }
            }
        }

        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            val status = item.optString("status")
            val isPartner = item.optString("participant_role") == "PARTNER"
            OutlinedCard(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                colors = CardDefaults.outlinedCardColors(containerColor = Color.White),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${item.optString("first_duty_date")} ↔ ${item.optString("second_duty_date")}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = AttendanceColors.Navy
                        )
                        val (statusLabel, statusBg, statusColor) = when (status) {
                            "PENDING_PARTNER" -> Triple("Menunggu Pasangan", Color(0xFFFEF3C7), Color(0xFFB45309))
                            "PENDING_APPROVAL" -> Triple("Menunggu Danru", Color(0xFFEEF2FF), Color(0xFF4338CA))
                            "APPLIED" -> Triple("Disetujui & Diterapkan", Color(0xFFECFDF5), Color(0xFF047857))
                            "REJECTED" -> Triple("Ditolak", Color(0xFFFEE2E2), Color(0xFFB91C1C))
                            "CANCELLED" -> Triple("Dibatalkan", Color(0xFFF1F5F9), Color(0xFF64748B))
                            else -> Triple(status, Color(0xFFF1F5F9), Color(0xFF334155))
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusBg
                        ) {
                            Text(
                                statusLabel,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = statusColor
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isPartner) Color(0xFFF0FDF4) else Color(0xFFF5F3FF),
                        border = BorderStroke(1.dp, if (isPartner) Color(0xFFBBF7D0) else Color(0xFFDDD6FE))
                    ) {
                        Text(
                            if (isPartner) "Peran: Penerima (Pasangan)" else "Peran: Pemohon Tukar Jaga",
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isPartner) Color(0xFF15803D) else Color(0xFF6D28D9)
                        )
                    }

                    val reasonNote = item.optString("reason_note").trim()
                    if (reasonNote.isNotBlank()) {
                        Text("Alasan: $reasonNote", fontSize = 12.sp, color = Color(0xFF475569))
                    }

                    if (isPartner && status == "PENDING_PARTNER") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { participantAction(item, "partner-decision", JSONObject().put("accept", true)) },
                                enabled = online && !busy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                                modifier = Modifier.weight(1f).height(38.dp)
                            ) {
                                Text("Setuju sebagai Rekan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { participantAction(item, "partner-decision", JSONObject().put("accept", false)) },
                                enabled = online && !busy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                                border = BorderStroke(1.dp, Color(0xFFFECACA)),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text("Tolak", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    if (status in setOf("PENDING_PARTNER", "PENDING_APPROVAL") && !isPartner) {
                        OutlinedButton(
                            onClick = { participantAction(item, "cancel") },
                            enabled = online && !busy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth().height(36.dp)
                        ) {
                            Text("Batalkan Pengajuan", fontSize = 11.5.sp, color = Color(0xFF64748B))
                        }
                    }
                }
            }
        }

        if (!isDanru && approvals.length() > 0) {
            Text("Keputusan DANRU", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = AttendanceColors.Navy)
            for (index in 0 until approvals.length()) {
                val item = approvals.optJSONObject(index) ?: continue
                OutlinedCard(
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFC7D2FE)),
                    colors = CardDefaults.outlinedCardColors(containerColor = Color(0xFFFBFBFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${item.optString("first_duty_date")} ↔ ${item.optString("second_duty_date")}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(item.optString("reason_note"))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { danruDecision(item, "APPROVE") },
                                enabled = online && !busy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669))
                            ) {
                                Text("Setujui Permohonan", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { danruDecision(item, "REJECT") },
                                enabled = online && !busy,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                                border = BorderStroke(1.dp, Color(0xFFFECACA))
                            ) {
                                Text("Tolak", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
