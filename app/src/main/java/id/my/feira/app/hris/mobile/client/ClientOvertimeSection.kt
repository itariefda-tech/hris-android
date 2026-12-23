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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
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
import id.my.feira.app.hris.mobile.attendance.AttendanceGlyph
import id.my.feira.app.hris.mobile.attendance.AttendanceIcon
import id.my.feira.app.hris.mobile.auth.AuthRepository
import id.my.feira.app.hris.mobile.auth.MobileResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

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
    // Mirrors Client Web App's 4 sections:
    // "pre_checkout" (Otorisasi sebelum checkout), "post_checkout" (Lembur Aktual & Duty Darurat),
    // "requests" (Overtime Request Inbox), "history" (Riwayat Disetujui)
    var sectionTab by remember { mutableStateOf("post_checkout") }
    var requestStatusFilter by remember { mutableStateOf("all") } // "all" | "submitted" | "approved" | "rejected" | "draft" | "cancelled"
    var detailItem by remember { mutableStateOf<ClientOvertimeItem?>(null) }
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
                is MobileResult.Success -> {
                    inbox = res.value
                    val items = res.value.items
                    val hasPendingPc = items.any {
                        it.kind == "authorization" &&
                            it.approvalTiming.equals("post_checkout", true) &&
                            it.status.equals("submitted", true)
                    }
                    val hasPendingPre = items.any {
                        it.kind == "authorization" &&
                            !it.approvalTiming.equals("post_checkout", true) &&
                            it.status.equals("submitted", true)
                    }
                    val hasPendingReq = items.any {
                        it.kind == "request" && it.status.equals("submitted", true)
                    }
                    if (!hasPendingPc && hasPendingPre) sectionTab = "pre_checkout"
                    else if (!hasPendingPc && !hasPendingPre && hasPendingReq) sectionTab = "requests"
                }
                is MobileResult.Failure -> onFeedback(res.error.message, true)
            }
            loading = false
        }
    }

    LaunchedEffect(siteId, accountReference) {
        loadInbox()
    }

    val current = inbox
    val allItems = current?.items.orEmpty()
    val filteredItems = remember(allItems, sectionTab, requestStatusFilter) {
        when (sectionTab) {
            "pre_checkout" -> allItems.filter {
                it.kind == "authorization" &&
                    !it.approvalTiming.equals("post_checkout", true) &&
                    it.status.lowercase(Locale.US) in setOf("submitted", "approved")
            }
            "post_checkout" -> allItems.filter {
                it.kind == "authorization" &&
                    it.approvalTiming.equals("post_checkout", true) &&
                    it.status.lowercase(Locale.US) in setOf("submitted", "approved", "rejected")
            }
            "requests" -> allItems.filter {
                it.kind == "request" &&
                    (requestStatusFilter == "all" || it.status.equals(requestStatusFilter, true))
            }
            else -> allItems.filter { it.status.equals("approved", true) }
        }
    }

    val prePending = remember(allItems) {
        allItems.count { it.kind == "authorization" && !it.approvalTiming.equals("post_checkout", true) && it.status.equals("submitted", true) }
    }
    val pcPending = remember(allItems) {
        allItems.count { it.kind == "authorization" && it.approvalTiming.equals("post_checkout", true) && it.status.equals("submitted", true) }
    }
    val reqPending = remember(allItems) {
        allItems.count { it.kind == "request" && it.status.equals("submitted", true) }
    }

    val palette = LocalClientPalette.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = palette.surface,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Approval Overtime & Duty", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = palette.ink)
                    Text("Otorisasi pre-checkout, pasca check-out, duty, & request inbox.", fontSize = 11.5.sp, color = palette.muted)
                }
                IconButton(onClick = { loadInbox() }, enabled = !loading) {
                    AttendanceIcon(
                        icon = AttendanceGlyph.Refresh,
                        modifier = Modifier.size(19.dp),
                        tint = if (loading) Color(0xFF94A3B8) else Color(0xFF102D51),
                    )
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

            // Level 2 Sub-buttons (Navy): 4 Web App Overtime sections
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "post_checkout" to if (pcPending > 0) "Pasca Check-out ($pcPending)" else "Pasca Check-out",
                    "pre_checkout" to if (prePending > 0) "Otorisasi ($prePending)" else "Otorisasi",
                    "requests" to if (reqPending > 0) "Request ($reqPending)" else "Request",
                    "history" to "Riwayat",
                ).forEach { (key, label) ->
                    val active = sectionTab == key
                    Surface(
                        onClick = { sectionTab = key },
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

            // Level 3 Sub-sub-buttons (Light Gray): status filter for Request Inbox
            if (sectionTab == "requests") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "all" to "Semua",
                        "submitted" to "Menunggu",
                        "approved" to "Approved",
                        "rejected" to "Rejected",
                        "draft" to "Draft",
                        "cancelled" to "Cancelled",
                    ).forEach { (stKey, stLabel) ->
                        val active = requestStatusFilter == stKey
                        Surface(
                            onClick = { requestStatusFilter = stKey },
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) Color(0xFFE2E8F0) else Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, if (active) Color(0xFF94A3B8) else Color(0xFFCBD5E1)),
                        ) {
                            Text(
                                stLabel,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color(0xFF102D51) else Color(0xFF64748B),
                            )
                        }
                    }
                }
            }

            if (loading && current == null) {
                Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color(0xFF102D51))
                }
            } else if (filteredItems.isEmpty()) {
                Text("Belum ada data lembur pada kategori ini.", fontSize = 12.sp, color = Color(0xFF6B7B8C))
            } else {
                filteredItems.forEach { item ->
                    OvertimeItemCard(
                        item = item,
                        onOpenDetail = { detailItem = item },
                        onApprove = { decisionItem = item; decisionMode = "approve" },
                        onReject = { decisionItem = item; decisionMode = "reject" },
                    )
                }
            }
        }
    }

    // Detail + Audit History Modal
    detailItem?.let { item ->
        AlertDialog(
            onDismissRequest = { detailItem = null },
            title = { Text("${if (item.kind == "request") "Request" else "Otorisasi"} #${item.id}") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${item.employeeName} (${item.employeeNip})", fontWeight = FontWeight.Bold, color = Color(0xFF102D51))
                    Text("Tanggal: ${item.workDate} · ${overtimeKindTitle(item)}", fontSize = 12.sp, color = Color(0xFF087F79), fontWeight = FontWeight.SemiBold)
                    Text("Status: ${overtimeHumanStatus(item)}", fontSize = 12.sp, color = Color(0xFF102D51))
                    item.timesheetId?.let { Text("Timesheet: #$it", fontSize = 12.sp, color = Color(0xFF475569)) }
                    item.eligibleMinutes?.let { Text("Durasi hasil kalkulasi: ${formatMinutesText(it)}", fontSize = 12.sp, color = Color(0xFF059669), fontWeight = FontWeight.SemiBold) }
                    if (item.status.equals("approved", true) && (item.kind == "request" || item.overtimePeriodStatus != null)) {
                        val (periodLabel, periodColor) = overtimePeriodBadge(item)
                        Text("Periode Overtime: $periodLabel", fontSize = 12.sp, color = periodColor, fontWeight = FontWeight.SemiBold)
                    }
                    item.policyVersion?.let { Text("Versi Policy: $it", fontSize = 11.5.sp, color = Color(0xFF64748B)) }
                    item.generatedRosterId?.let { Text("Roster Terbuat: #$it", fontSize = 12.sp, color = Color(0xFF059669)) }
                    if (!item.checkinTime.isNullOrBlank() || !item.checkoutTime.isNullOrBlank()) {
                        Text("Check-in / Out: ${item.checkinTime ?: "-"} s/d ${item.checkoutTime ?: "-"}", fontSize = 12.sp, color = Color(0xFF475569))
                    }
                    if (!item.instructedByName.isNullOrBlank()) {
                        Text("Instruksi PIC: ${item.instructedByName} (${item.instructedByRole ?: "-"} · ${channelLabel(item.instructionChannel)})", fontSize = 12.sp, color = Color(0xFF475569))
                    }
                    item.incidentReference?.let { Text("Ref Insiden: $it", fontSize = 12.sp, color = Color(0xFF475569)) }
                    item.replacementEmployeeName?.let { Text("Menggantikan: $it", fontSize = 12.sp, color = Color(0xFF475569)) }
                    item.reason?.let { Text("Alasan: $it", fontSize = 12.sp, color = Color(0xFF334155)) }
                    item.rejectionReason?.let { Text("Alasan Tolak: $it", fontSize = 12.sp, color = Color(0xFFDC2626)) }
                    if (item.approvalRoutingActive) {
                        Text("Keputusan wajib dilakukan melalui Approval Routing yang aktif.", fontSize = 11.5.sp, color = Color(0xFFD97706), fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Histori Keputusan:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF102D51))
                    if (item.history.isEmpty()) {
                        Text("Belum ada catatan histori.", fontSize = 11.5.sp, color = Color(0xFF6B7B8C))
                    } else {
                        item.history.forEach { h ->
                            Text("• ${h.action} (${h.createdAt})", fontSize = 11.5.sp, color = Color(0xFF475569))
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.canReject) {
                        TextButton(onClick = {
                            decisionItem = item
                            decisionMode = "reject"
                            detailItem = null
                        }) { Text("Tolak", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold) }
                    }
                    if (item.canApprove) {
                        Button(
                            onClick = {
                                decisionItem = item
                                decisionMode = "approve"
                                detailItem = null
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF087F79)),
                        ) { Text("Setujui") }
                    }
                    TextButton(onClick = { detailItem = null }) { Text("Tutup") }
                }
            },
        )
    }

    // Decision Modal matching openOvertimeDecision in Web App
    val activeDecisionItem = decisionItem
    if (activeDecisionItem != null) {
        val isPostCheckout = activeDecisionItem.kind == "authorization" &&
            activeDecisionItem.approvalTiming.equals("post_checkout", true)
        val isPostDuty = activeDecisionItem.kind == "authorization" &&
            activeDecisionItem.authorizationType == "duty" &&
            isPostCheckout
        val isDutyApproval = activeDecisionItem.kind == "authorization" &&
            activeDecisionItem.authorizationType == "duty" &&
            decisionMode == "approve"
        val useReplacementSelector = isDutyApproval &&
            activeDecisionItem.dutyMode == "replacement" &&
            (activeDecisionItem.dutyReplacementOptions.isNotEmpty() || !isPostDuty)

        var note by remember(activeDecisionItem.id, decisionMode) { mutableStateOf("") }
        var selectedRepId by remember(activeDecisionItem.id) {
            mutableStateOf(activeDecisionItem.dutyReplacementOptions.firstOrNull()?.id)
        }
        var selectedShiftId by remember(activeDecisionItem.id) {
            mutableStateOf(activeDecisionItem.dutyShiftOptions.firstOrNull()?.id)
        }
        var submitting by remember { mutableStateOf(false) }

        val dutySelectionMissing = isDutyApproval && (
            (useReplacementSelector && selectedRepId == null) ||
                (!useReplacementSelector && selectedShiftId == null)
            )
        val actualMin = if (activeDecisionItem.observedMinutes > 0) activeDecisionItem.observedMinutes else activeDecisionItem.requestedMinutes

        AlertDialog(
            onDismissRequest = { if (!submitting) decisionItem = null },
            title = {
                Text(
                    when {
                        isPostDuty && decisionMode == "approve" -> "Setujui 1 Hari Duty Susulan / Darurat"
                        isPostDuty -> "Tolak Duty Darurat"
                        isPostCheckout && decisionMode == "approve" -> "Setujui Lembur Aktual (Penuh)"
                        isPostCheckout -> "Tolak Lembur Aktual"
                        decisionMode == "approve" -> "Setujui Pengajuan Lembur"
                        else -> "Tolak Pengajuan Lembur"
                    }
                )
            },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${activeDecisionItem.employeeName} · ${activeDecisionItem.workDate} · ${formatMinutesText(actualMin)}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFF102D51),
                    )
                    val policyGuidance = when {
                        decisionMode == "reject" -> "Alasan penolakan wajib diisi dan akan masuk ke histori keputusan audit."
                        isPostDuty -> "Pilih Shift Site acuan untuk menetapkan target jam duty (toleransi ${activeDecisionItem.dutyShortfallToleranceMinutes} mnt, cap ${formatMinutesText(activeDecisionItem.dutyMaximumMinutes)}). Roster historis tidak diubah."
                        isPostCheckout -> "Durasi aktual penuh (${formatMinutesText(actualMin)}) dikunci dari bukti absensi (all-or-nothing).${if (activeDecisionItem.exceedsPolicyMax) " Catatan: melebihi batas harian policy." else ""} Perubahan bukti absensi otomatis memblokir approval."
                        activeDecisionItem.kind == "authorization" && activeDecisionItem.authorizationType == "duty" ->
                            if (activeDecisionItem.dutyMode == "replacement")
                                "Pilih pegawai ber-roster pada tanggal tersebut. Shift pemohon mengikuti shift roster itu."
                            else "Pilih Shift Site aktif. Setelah approval, sistem membuat roster satu hari untuk pemohon."
                        activeDecisionItem.kind == "authorization" ->
                            "Persetujuan menetapkan plafon durasi maksimum. Jam aktual dicatat dari check-out dan klaim dibentuk setelah Timesheet approved."
                        else -> "Approve menjalankan kalkulasi Overtime sesuai policy tenant; Payroll menunggu periode Timesheet/Overtime dikunci."
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    ) {
                        Text(policyGuidance, Modifier.padding(10.dp), fontSize = 11.5.sp, color = Color(0xFF334155))
                    }

                    if (isDutyApproval) {
                        if (useReplacementSelector) {
                            Text("Pegawai yang Roster/Shift-nya Digantikan:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            if (activeDecisionItem.dutyReplacementOptions.isEmpty()) {
                                Text(
                                    "Tidak ada roster Employee yang dapat dipilih pada tanggal ini.",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFFDC2626),
                                )
                            } else {
                                activeDecisionItem.dutyReplacementOptions.forEach { opt ->
                                    Row(
                                        Modifier.fillMaxWidth().clickable { selectedRepId = opt.id },
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RadioButton(selected = selectedRepId == opt.id, onClick = { selectedRepId = opt.id })
                                        Text(opt.label, fontSize = 12.sp)
                                    }
                                }
                            }
                        } else {
                            Text(
                                if (isPostDuty) "Shift Site Acuan Durasi 1 Hari Duty:" else "Shift Site untuk Penambahan Personel:",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                            )
                            if (activeDecisionItem.dutyShiftOptions.isEmpty()) {
                                Text(
                                    "Tidak ada Shift Site aktif yang tersedia untuk tanggal ini.",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFFDC2626),
                                )
                            } else {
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
                    }

                    if (isPostCheckout && decisionMode == "reject") {
                        Text("Alasan cepat:", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Lupa check-out", "Tidak ada instruksi lembur", "Tidak ada perintah penebalan", "Durasi tidak sesuai").forEach { preset ->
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
                    enabled = !submitting && !dutySelectionMissing && (decisionMode == "approve" || note.trim().isNotBlank()),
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
                                        siteId = siteId,
                                        kind = activeDecisionItem.kind,
                                        itemId = activeDecisionItem.id,
                                        decision = decisionMode,
                                        note = note.trim().takeIf { it.isNotBlank() },
                                        dutyTargetEmployeeId = if (useReplacementSelector) selectedRepId else null,
                                        dutyShiftId = if (isDutyApproval && !useReplacementSelector) selectedShiftId else null,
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
private fun OvertimeItemCard(
    item: ClientOvertimeItem,
    onOpenDetail: () -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val palette = LocalClientPalette.current
    val isPostDuty = item.authorizationType == "duty" && item.approvalTiming.equals("post_checkout", true)
    val isPostCheckout = item.kind == "authorization" && item.approvalTiming.equals("post_checkout", true)
    val statusColor = when (item.status.lowercase(Locale.US)) {
        "approved" -> Color(0xFF059669)
        "rejected" -> Color(0xFFDC2626)
        "cancelled" -> Color(0xFF64748B)
        else -> Color(0xFFD97706)
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceAlt,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth().clickable { onOpenDetail() },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(item.employeeName, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.ink)
                    if (item.employeeNip != "-") {
                        Text("NIP: ${item.employeeNip}", fontSize = 10.5.sp, color = palette.muted)
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(overtimeHumanStatus(item), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = statusColor)
                    if (item.status.equals("approved", true) && (item.kind == "request" || item.overtimePeriodStatus != null)) {
                        val (periodLabel, periodColor) = overtimePeriodBadge(item)
                        InlineTag(periodLabel, periodColor)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${item.workDate} · ${overtimeKindTitle(item)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF087F79))
                if (isPostDuty) {
                    InlineTag("DARURAT / POST-DUTY", Color(0xFFD97706))
                }
                if (item.isOverdue) {
                    InlineTag("Overdue SLA ${item.slaHours}j", Color(0xFFDC2626))
                }
            }

            if (item.exceedsPolicyMax && item.policyMaxMinutes != null) {
                InlineTag("Melebihi Cap Policy (${formatMinutesText(item.policyMaxMinutes)})", Color(0xFFDC2626))
            }

            if (!item.scheduleStart.isNullOrBlank() || !item.scheduleEnd.isNullOrBlank()) {
                val shiftLine = buildString {
                    append("Jadwal: ${item.scheduleStart ?: "--:--"}–${item.scheduleEnd ?: "--:--"}")
                    if (item.isOvernight) append(" (+1)")
                    if (isPostDuty) append(" · Tol. ${item.dutyShortfallToleranceMinutes}m · Cap ${formatMinutesText(item.dutyMaximumMinutes)}")
                }
                Text(shiftLine, fontSize = 11.sp, color = Color(0xFF475569))
            }

            val durSummary = buildString {
                if (item.kind == "authorization" && !isPostCheckout && item.authorizationType != "duty") {
                    if (item.status.equals("approved", true)) {
                        append("Plafon: ${formatMinutesText(item.approvedMinutes ?: item.requestedMinutes)}")
                        append(" · Aktual/Live: ${formatMinutesText(item.liveOvertimeMinutes)}")
                    } else {
                        append("Diminta: ${formatMinutesText(item.requestedMinutes)} · Menunggu approval")
                    }
                } else if (item.authorizationType == "duty" && !isPostCheckout) {
                    append("1 Hari Duty · ${item.dutyModeLabel ?: item.dutyMode ?: "Duty"}")
                    item.generatedRosterId?.let { append(" · Roster #$it dibuat") }
                } else if (item.approvedMinutes != null && item.approvedMinutes > 0) {
                    append("Disetujui: ${formatMinutesText(item.approvedMinutes)}")
                } else if (item.observedMinutes > 0) {
                    append("Aktual: ${formatMinutesText(item.observedMinutes)}")
                } else if (item.requestedMinutes > 0) {
                    append("Diajukan: ${formatMinutesText(item.requestedMinutes)}")
                }
                item.eligibleMinutes?.let { append(" · Kalkulasi: ${formatMinutesText(it)}") }
            }
            if (durSummary.isNotBlank()) {
                Text(durSummary, fontSize = 11.5.sp, color = Color(0xFF102D51), fontWeight = FontWeight.Medium)
            }

            if (item.liveOverCapMinutes > 0) {
                Text(
                    "Melebihi plafon ${formatMinutesText(item.liveOverCapMinutes)}; kelebihan tidak dihitung overtime disetujui.",
                    fontSize = 11.sp,
                    color = Color(0xFFDC2626),
                )
            }

            if (!item.checkinTime.isNullOrBlank() || !item.checkoutTime.isNullOrBlank()) {
                Text("In: ${item.checkinTime ?: "-"} · Out: ${item.checkoutTime ?: "-"}", fontSize = 11.sp, color = Color(0xFF475569))
            }
            if (!item.instructedByName.isNullOrBlank()) {
                Text(
                    "Instruksi: ${item.instructedByName} · ${item.instructedByRole ?: "-"} (${channelLabel(item.instructionChannel)})",
                    fontSize = 11.sp,
                    color = Color(0xFF475569),
                )
            }
            item.replacementEmployeeName?.let { Text("Menggantikan: $it", fontSize = 11.sp, color = Color(0xFF475569)) }
            item.incidentReference?.let { Text("Ref insiden: $it", fontSize = 11.sp, color = Color(0xFF475569)) }
            item.reason?.let { Text(it, fontSize = 11.5.sp, color = Color(0xFF6B7B8C)) }
            item.rejectionReason?.let { Text("Alasan tolak: $it", fontSize = 11.sp, color = Color(0xFFDC2626)) }
            if (item.approvalRoutingActive) {
                Text("Diproses melalui Approval Routing", fontSize = 11.sp, color = Color(0xFFD97706), fontWeight = FontWeight.SemiBold)
            }

            if (item.canApprove || item.canReject) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.canReject) {
                        OutlinedButton(
                            onClick = onReject,
                            modifier = Modifier.weight(1f),
                        ) { Text("Tolak", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold) }
                    }
                    if (item.canApprove) {
                        val approveText = when {
                            isPostDuty -> "Approve 1 Duty"
                            isPostCheckout -> "Approve Penuh"
                            else -> "Setujui"
                        }
                        Button(
                            onClick = onApprove,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF087F79)),
                        ) { Text(approveText, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}

@Composable
private fun InlineTag(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.12f),
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

private fun overtimeKindTitle(item: ClientOvertimeItem): String = when {
    item.kind == "request" -> item.dutyModeLabel ?: if (item.authorizationType == "duty") "Hari (Request)" else "Jam (Request)"
    item.authorizationType == "duty" && item.approvalTiming.equals("post_checkout", true) -> "Setelah Check-out · Hari"
    item.authorizationType == "duty" -> "Hari (Duty)"
    item.approvalTiming.equals("post_checkout", true) -> "Setelah Check-out · Jam"
    else -> "Jam"
}

private fun overtimePeriodBadge(item: ClientOvertimeItem): Pair<String, Color> {
    val locked = item.overtimePeriodStatus.equals("locked", ignoreCase = true)
    return if (locked) "Siap Payroll" to Color(0xFF059669) else "Menunggu lock periode" to Color(0xFFD97706)
}

private fun overtimeHumanStatus(item: ClientOvertimeItem): String {
    val st = item.status.lowercase(Locale.US)
    val live = item.liveStatus?.lowercase(Locale.US)
    val isPostDuty = item.authorizationType == "duty" && item.approvalTiming.equals("post_checkout", true)
    return when {
        st == "submitted" && isPostDuty -> "Duty Darurat Menunggu"
        st == "submitted" -> "Menunggu PIC"
        st == "rejected" -> "Ditolak"
        st == "cancelled" -> "Dibatalkan"
        item.authorizationType == "duty" && live == "claim_created" -> "Duty Tercatat"
        isPostDuty && st == "approved" -> "Post-Duty Disetujui"
        item.authorizationType == "duty" && st == "approved" -> "Roster Duty Dibuat"
        live == "in_progress" -> "Overtime Berjalan"
        live == "over_cap" -> "Plafon Terlampaui"
        live == "claim_created" -> "Klaim Terkirim"
        live == "claim_conflict" -> "Konflik Klaim"
        live == "policy_blocked" -> "Terblokir Policy"
        live == "checkout_recorded" -> "Check-out Tercatat"
        st == "approved" -> "Disetujui"
        else -> item.status.uppercase(Locale.US)
    }
}

private fun formatMinutesText(minutes: Int): String {
    val m = minutes.coerceAtLeast(0)
    val h = m / 60
    val rem = m % 60
    return when {
        h > 0 && rem > 0 -> "${h}j ${rem}m"
        h > 0 -> "${h} jam"
        else -> "$m mnt"
    }
}

private fun channelLabel(raw: String?): String = when (raw?.lowercase(Locale.US)) {
    "verbal" -> "Verbal"
    "whatsapp" -> "WhatsApp"
    "email" -> "Email"
    "memo" -> "Memo"
    "lainnya" -> "Lainnya"
    else -> raw ?: "-"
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
