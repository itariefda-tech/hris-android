package id.my.feira.app.hris.mobile.client

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.feira.app.hris.mobile.auth.AuthRepository
import id.my.feira.app.hris.mobile.auth.MobileResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ClientOvertimeApprovalCard(
    accountReference: String,
    siteId: Int,
    auth: AuthRepository,
    clientApi: ClientDashboardApi,
    onFeedback: (String, Boolean) -> Unit,
    onChanged: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var inbox by remember(siteId) { mutableStateOf<ClientOvertimeInbox?>(null) }
    var loading by remember(siteId) { mutableStateOf(false) }
    var filterTab by remember { mutableStateOf("submitted") } // "submitted" | "post_checkout" | "approved" | "all"
    var decisionItem by remember { mutableStateOf<ClientOvertimeItem?>(null) }
    var decisionMode by remember { mutableStateOf("approve") } // "approve" | "reject"

    fun loadInbox() {
        if (siteId <= 0) return
        scope.launch {
            loading = true
            val res = withContext(Dispatchers.IO) {
                auth.authorized(accountReference) { session ->
                    clientApi.fetchOvertimeInbox(session.accessToken, session.deviceSessionId, siteId, null)
                }
            }
            when (res) {
                is MobileResult.Success -> inbox = res.value
                is MobileResult.Failure -> onFeedback(res.error.message, true)
            }
            loading = false
        }
    }

    LaunchedEffect(siteId, accountReference) {
        loadInbox()
    }

    val current = inbox
    val filteredItems = remember(current, filterTab) {
        val list = current?.items.orEmpty()
        when (filterTab) {
            "submitted" -> list.filter { it.status.equals("submitted", true) || it.status.equals("pending", true) }
            "post_checkout" -> list.filter { it.approvalTiming.equals("post_checkout", true) }
            "approved" -> list.filter { it.status.equals("approved", true) }
            else -> list
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = BorderStroke(1.dp, Color(0xFFDFE8EA)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Approval Overtime & Duty", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF102D51))
                    Text("Kelola persetujuan lembur jam, duty 1 hari, dan lembur aktual.", fontSize = 11.5.sp, color = Color(0xFF6B7B8C))
                }
                OutlinedButton(onClick = { loadInbox() }, enabled = !loading) {
                    Text(if (loading) "..." else "Refresh", fontSize = 11.5.sp)
                }
            }

            current?.summary?.let { s ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OvertimeMiniKpi("Pending", s.pendingCount.toString(), Color(0xFFD97706), Modifier.weight(1f))
                    OvertimeMiniKpi("Approved", s.approvedCount.toString(), Color(0xFF059669), Modifier.weight(1f))
                    OvertimeMiniKpi("Rejected", s.rejectedCount.toString(), Color(0xFFDC2626), Modifier.weight(1f))
                    OvertimeMiniKpi("Menit", s.totalMinutes.toString(), Color(0xFF2677A0), Modifier.weight(1f))
                }
            }

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "submitted" to "Menunggu",
                    "post_checkout" to "Pasca Check-out",
                    "approved" to "Disetujui",
                    "all" to "Semua",
                ).forEach { (key, label) ->
                    val active = filterTab == key
                    Surface(
                        onClick = { filterTab = key },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) Color(0xFF102D51) else Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, if (active) Color(0xFF102D51) else Color(0xFFCBD5E1)),
                    ) {
                        Text(
                            label,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else Color(0xFF102D51),
                        )
                    }
                }
            }

            if (loading && current == null) {
                Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF102D51))
                }
            } else if (filteredItems.isEmpty()) {
                Text("Belum ada pengajuan lembur pada kategori ini.", fontSize = 12.sp, color = Color(0xFF6B7B8C))
            } else {
                filteredItems.forEach { item ->
                    val kindLabel = when {
                        item.authorizationType == "duty" && item.approvalTiming == "post_checkout" -> "Setelah Check-out · Hari"
                        item.authorizationType == "duty" -> "Hari (Duty)"
                        item.approvalTiming == "post_checkout" -> "Setelah Check-out · Jam"
                        else -> "Jam"
                    }
                    val statusColor = when (item.status.lowercase()) {
                        "approved" -> Color(0xFF059669)
                        "rejected" -> Color(0xFFDC2626)
                        "cancelled" -> Color(0xFF64748B)
                        else -> Color(0xFFD97706)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(item.employeeName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF102D51), modifier = Modifier.weight(1f))
                                Text(item.status.uppercase(), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = statusColor)
                            }
                            Text("${item.workDate} · $kindLabel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF087F79))
                            val durVal = when {
                                item.approvedMinutes != null && item.approvedMinutes > 0 -> "Disetujui ${item.approvedMinutes} mnt"
                                item.observedMinutes > 0 -> "Aktual ${item.observedMinutes} mnt"
                                item.requestedMinutes > 0 -> "Diajukan ${item.requestedMinutes} mnt"
                                else -> null
                            }
                            if (durVal != null) {
                                Text(durVal, fontSize = 11.5.sp, color = Color(0xFF102D51))
                            }
                            if (!item.checkinTime.isNullOrBlank() || !item.checkoutTime.isNullOrBlank()) {
                                Text(
                                    "Absensi: ${item.checkinTime ?: "-"} s/d ${item.checkoutTime ?: "-"}",
                                    fontSize = 11.sp,
                                    color = Color(0xFF475569),
                                )
                            }
                            if (!item.instructedByName.isNullOrBlank()) {
                                Text(
                                    "Instruksi: ${item.instructedByName} (${item.instructionChannel ?: "-"})",
                                    fontSize = 11.sp,
                                    color = Color(0xFF475569),
                                )
                            }
                            if (!item.reason.isNullOrBlank()) {
                                Text(item.reason, fontSize = 11.5.sp, color = Color(0xFF6B7B8C))
                            }
                            if (!item.rejectionReason.isNullOrBlank()) {
                                Text("Catatan: ${item.rejectionReason}", fontSize = 11.sp, color = Color(0xFFDC2626))
                            }
                            if (item.canApprove || item.canReject) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (item.canReject) {
                                        OutlinedButton(
                                            onClick = { decisionItem = item; decisionMode = "reject" },
                                            modifier = Modifier.weight(1f),
                                        ) { Text("Tolak", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold) }
                                    }
                                    if (item.canApprove) {
                                        Button(
                                            onClick = { decisionItem = item; decisionMode = "approve" },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF087F79)),
                                        ) { Text("Setujui", fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val activeDecisionItem = decisionItem
    if (activeDecisionItem != null) {
        var note by remember(activeDecisionItem.id, decisionMode) { mutableStateOf("") }
        var selectedRepId by remember(activeDecisionItem.id) {
            mutableStateOf(activeDecisionItem.dutyReplacementOptions.firstOrNull()?.id)
        }
        var selectedShiftId by remember(activeDecisionItem.id) {
            mutableStateOf(activeDecisionItem.dutyShiftOptions.firstOrNull()?.id)
        }
        var submitting by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { if (!submitting) decisionItem = null },
            title = {
                Text(if (decisionMode == "approve") "Setujui Lembur" else "Tolak Pengajuan Lembur")
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${activeDecisionItem.employeeName} · ${activeDecisionItem.workDate}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    if (decisionMode == "approve" && activeDecisionItem.authorizationType == "duty") {
                        if (activeDecisionItem.dutyMode == "replacement" && activeDecisionItem.dutyReplacementOptions.isNotEmpty()) {
                            Text("Pilih Pegawai yang Digantikan:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            activeDecisionItem.dutyReplacementOptions.forEach { opt ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { selectedRepId = opt.id },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected = selectedRepId == opt.id, onClick = { selectedRepId = opt.id })
                                    Text(opt.label, fontSize = 12.sp)
                                }
                            }
                        } else if (activeDecisionItem.dutyShiftOptions.isNotEmpty()) {
                            Text("Pilih Shift Acuan Duty:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            activeDecisionItem.dutyShiftOptions.forEach { opt ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { selectedShiftId = opt.id },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected = selectedShiftId == opt.id, onClick = { selectedShiftId = opt.id })
                                    Text(opt.label, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    if (decisionMode == "reject") {
                        Text("Alasan cepat:", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Tidak ada instruksi PIC", "Durasi tidak sesuai", "Sudah selesai sebelum akhir shift").forEach { preset ->
                                Surface(
                                    onClick = { note = preset },
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF1F5F9),
                                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                                ) {
                                    Text(preset, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(if (decisionMode == "reject") "Alasan Penolakan (Wajib)" else "Catatan Approval (Opsional)") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !submitting && (decisionMode == "approve" || note.trim().isNotBlank()),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (decisionMode == "approve") Color(0xFF087F79) else Color(0xFFDC2626),
                    ),
                    onClick = {
                        submitting = true
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                auth.authorized(accountReference) { session ->
                                    clientApi.decideOvertime(
                                        accessToken = session.accessToken,
                                        deviceSessionId = session.deviceSessionId,
                                        kind = activeDecisionItem.kind,
                                        itemId = activeDecisionItem.id,
                                        decision = decisionMode,
                                        note = note.trim().takeIf { it.isNotBlank() },
                                        dutyTargetEmployeeId = if (decisionMode == "approve" && activeDecisionItem.dutyMode == "replacement") selectedRepId else null,
                                        dutyShiftId = if (decisionMode == "approve" && activeDecisionItem.authorizationType == "duty" && activeDecisionItem.dutyMode != "replacement") selectedShiftId else null,
                                    )
                                }
                            }
                            submitting = false
                            when (res) {
                                is MobileResult.Success -> {
                                    decisionItem = null
                                    onFeedback(res.value, false)
                                    loadInbox()
                                    onChanged()
                                }
                                is MobileResult.Failure -> onFeedback(res.error.message, true)
                            }
                        }
                    },
                ) {
                    Text(if (submitting) "Menyimpan..." else if (decisionMode == "approve") "Setujui" else "Tolak")
                }
            },
            dismissButton = {
                TextButton(enabled = !submitting, onClick = { decisionItem = null }) { Text("Batal") }
            },
        )
    }
}

@Composable
private fun OvertimeMiniKpi(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.25f)),
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontSize = 10.sp, color = Color(0xFF6B7B8C), fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(value, fontSize = 15.sp, color = color, fontWeight = FontWeight.ExtraBold)
        }
    }
}
