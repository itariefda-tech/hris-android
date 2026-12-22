package id.my.feira.app.hris.mobile.attendance

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.MobileRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

private fun formatDurationLabel(minutes: Int): String {
    if (minutes <= 0) return "0 menit"
    val hrs = minutes / 60
    val mins = minutes % 60
    return when {
        hrs > 0 && mins > 0 -> "$hrs jam $mins mnt"
        hrs > 0 -> "$hrs jam"
        else -> "$mins menit"
    }
}

private fun parseCandidateList(data: JSONObject): Pair<List<OvertimeCandidateItem>, OvertimeCandidatePolicy> {
    val arr = data.optJSONArray("items") ?: JSONArray()
    val items = (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val blockersArr = obj.optJSONArray("blockers") ?: JSONArray()
        val blockers = (0 until blockersArr.length()).mapNotNull { j ->
            val b = blockersArr.optJSONObject(j)
            b?.optString("message")?.takeIf { it.isNotBlank() } ?: b?.optString("code")?.takeIf { it.isNotBlank() }
        }
        OvertimeCandidateItem(
            workDate = obj.optString("work_date"),
            observedMinutes = obj.optInt("observed_minutes", 0),
            checkinAt = obj.optString("checkin_at").takeIf { it.isNotBlank() },
            checkoutAt = obj.optString("checkout_at").takeIf { it.isNotBlank() },
            scheduleStart = obj.optString("schedule_start").takeIf { it.isNotBlank() },
            scheduleEnd = obj.optString("schedule_end").takeIf { it.isNotBlank() },
            shiftName = obj.optString("shift_name").takeIf { it.isNotBlank() },
            daySourceLabel = obj.optString("day_source_label").takeIf { it.isNotBlank() }
                ?: obj.optString("day_source").takeIf { it.isNotBlank() },
            eligible = obj.optBoolean("eligible", false),
            exceedsPolicyMax = obj.optBoolean("exceeds_policy_max", false),
            policyMaximumMinutes = obj.optInt("policy_maximum_minutes", 0),
            dutyShortfallToleranceMinutes = obj.optInt("duty_shortfall_tolerance_minutes", 90),
            dutyMaximumMinutes = obj.optInt("duty_maximum_minutes", 720),
            dutyBelowMinimumBehavior = obj.optString("duty_below_minimum_behavior").takeIf { it.isNotBlank() },
            blockers = blockers,
        )
    }
    val polObj = data.optJSONObject("policy")
    val policy = OvertimeCandidatePolicy(
        enabled = polObj?.optBoolean("enabled", items.isNotEmpty()) ?: items.isNotEmpty(),
        policyName = polObj?.optString("policy_name")?.takeIf { it.isNotBlank() },
        emptyReason = polObj?.optString("empty_reason")?.takeIf { it.isNotBlank() },
        maxDays = polObj?.optInt("post_checkout_max_days", 0) ?: 0,
        minimumEligibleMinutes = polObj?.optInt("minimum_eligible_minutes", 30) ?: 30,
    )
    return items to policy
}

private fun JSONObject.optCleanString(key: String): String? {
    if (isNull(key)) return null
    return optString(key).takeIf { it.isNotBlank() && it != "null" }
}

internal fun parseOvertimeHistory(data: JSONObject): List<OvertimeAuthorizationItem> {
    val arr = data.optJSONArray("items") ?: JSONArray()
    return (0 until arr.length()).mapNotNull { i ->
        val obj = arr.optJSONObject(i) ?: return@mapNotNull null
        val status = obj.optString("status", "submitted")
        val actions = obj.optJSONObject("allowed_actions")
        val canCancel = when {
            actions?.has("cancel") == true -> actions.optBoolean("cancel", false)
            actions?.has("can_cancel") == true -> actions.optBoolean("can_cancel", false)
            else -> status.equals("submitted", ignoreCase = true) || status.equals("PENDING", ignoreCase = true)
        }
        OvertimeAuthorizationItem(
            id = obj.optLong("id"),
            workDate = obj.optString("work_date"),
            authorizationType = obj.optString("authorization_type", "hours"),
            approvalTiming = obj.optString("approval_timing", "pre_checkout"),
            dutyMode = obj.optCleanString("duty_mode"),
            requestedMinutes = obj.optInt("requested_minutes", 0),
            approvedMinutes = if (obj.has("approved_minutes") && !obj.isNull("approved_minutes")) obj.optInt("approved_minutes") else null,
            observedMinutes = if (obj.has("observed_minutes") && !obj.isNull("observed_minutes")) obj.optInt("observed_minutes") else null,
            status = status,
            reason = obj.optCleanString("reason"),
            rejectionReason = obj.optCleanString("rejection_reason") ?: obj.optCleanString("decision_note"),
            instructedByName = obj.optCleanString("instructed_by_name"),
            canCancel = canCancel,
            createdAt = obj.optCleanString("created_at"),
        )
    }
}

@Composable
internal fun OvertimeSection(
    accountReference: String,
    today: AttendanceTodayContext? = null,
    showHistory: Boolean = false,
    onSubmitted: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val runtime = remember { MobileRuntime.from(context) }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("dd-MM-yyyy") }

    var kind by remember { mutableStateOf("hours") } // "hours" | "duty" | "post_checkout" | "post_duty"
    var postSubKind by remember { mutableStateOf("post_checkout") }
    var hoursText by remember { mutableStateOf("2") }
    var dutyDate by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var dutyMode by remember { mutableStateOf("addition") }
    var reason by remember { mutableStateOf("") }

    // Post-checkout & Post-duty shared instruction fields
    var selectedPcDate by remember { mutableStateOf("") }
    var pcConfirmed by remember { mutableStateOf(false) }
    var pcByName by remember { mutableStateOf("") }
    var pcByRole by remember { mutableStateOf("") }
    var pcChannel by remember { mutableStateOf("verbal") }

    var selectedPdDate by remember { mutableStateOf("") }
    var pdMode by remember { mutableStateOf("addition") }
    var pdConfirmed by remember { mutableStateOf(false) }
    var pdByName by remember { mutableStateOf("") }
    var pdByRole by remember { mutableStateOf("") }
    var pdChannel by remember { mutableStateOf("verbal") }
    var pdIncidentRef by remember { mutableStateOf("") }

    var pcCandidates by remember(accountReference) { mutableStateOf<List<OvertimeCandidateItem>>(emptyList()) }
    var pcPolicy by remember(accountReference) { mutableStateOf(OvertimeCandidatePolicy()) }
    var pdCandidates by remember(accountReference) { mutableStateOf<List<OvertimeCandidateItem>>(emptyList()) }
    var pdPolicy by remember(accountReference) { mutableStateOf(OvertimeCandidatePolicy()) }
    var history by remember(accountReference) { mutableStateOf<List<OvertimeAuthorizationItem>?>(null) }

    var isLoading by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isFeedbackError by remember { mutableStateOf(false) }

    val showPostCheckoutTab = pcPolicy.enabled || pcCandidates.isNotEmpty() || today?.overtimePolicy?.allowPostCheckoutApproval == true
    val showPostDutyTab = pdPolicy.enabled || pdCandidates.isNotEmpty() || today?.overtimePolicy?.allowPostDutyApproval == true

    fun loadAll() {
        if (isLoading) return
        isLoading = true
        scope.launch {
            val histRes = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) { runtime.api.employeeRequest("GET", "/overtime/authorizations?limit=100", null, it.accessToken, it.deviceSessionId) }
            }
            val pcRes = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) { runtime.api.employeeRequest("GET", "/overtime/authorizations/post-checkout-candidates?limit=10", null, it.accessToken, it.deviceSessionId) }
            }
            val pdRes = withContext(Dispatchers.IO) {
                runtime.auth.authorized(accountReference) { runtime.api.employeeRequest("GET", "/overtime/authorizations/post-duty-candidates?limit=10", null, it.accessToken, it.deviceSessionId) }
            }
            isLoading = false
            if (histRes is MobileResult.Success) history = parseOvertimeHistory(histRes.value)
            if (pcRes is MobileResult.Success) {
                val (items, pol) = parseCandidateList(pcRes.value)
                pcCandidates = items
                pcPolicy = pol
                if (selectedPcDate.isBlank() || items.none { it.workDate == selectedPcDate }) {
                    selectedPcDate = (items.firstOrNull { it.eligible } ?: items.firstOrNull())?.workDate.orEmpty()
                }
            }
            if (pdRes is MobileResult.Success) {
                val (items, pol) = parseCandidateList(pdRes.value)
                pdCandidates = items
                pdPolicy = pol
                if (selectedPdDate.isBlank() || items.none { it.workDate == selectedPdDate }) {
                    selectedPdDate = (items.firstOrNull { it.eligible } ?: items.firstOrNull())?.workDate.orEmpty()
                }
            }
        }
    }

    LaunchedEffect(accountReference) { loadAll() }

    val channelOptions = listOf(
        "verbal" to "Verbal / Langsung",
        "whatsapp" to "WhatsApp",
        "email" to "Email",
        "memo" to "Memo / Surat Tugas",
        "lainnya" to "Lainnya",
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AttendancePanel(warm = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Pengajuan Overtime", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = AttendanceColors.Navy, modifier = Modifier.weight(1f))
                    IconButton(onClick = { loadAll() }, enabled = !isLoading) {
                        AttendanceIcon(
                            AttendanceGlyph.Refresh,
                            Modifier.size(20.dp),
                            if (isLoading) AttendanceColors.Muted else AttendanceColors.Navy,
                        )
                    }
                }

                // Level 1 Tabs: Jam | Hari | Setelah Check-out (Level 2: Jam | Hari)
                val hasPostGroup = showPostCheckoutTab || showPostDutyTab
                val activeTopTab = if (kind == "post_checkout" || kind == "post_duty") "post_group" else kind
                val kindOptions = buildList {
                    add("hours" to "Jam")
                    add("duty" to "Hari")
                    if (hasPostGroup) add("post_group" to "Setelah Check-out")
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    kindOptions.forEach { (id, label) ->
                        val active = activeTopTab == id
                        Surface(
                            onClick = {
                                feedbackMessage = null
                                kind = if (id == "post_group") {
                                    val resolved = when {
                                        postSubKind == "post_duty" && showPostDutyTab -> "post_duty"
                                        showPostCheckoutTab -> "post_checkout"
                                        else -> "post_duty"
                                    }
                                    postSubKind = resolved
                                    resolved
                                } else {
                                    id
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) AttendanceColors.Navy else Color.White,
                            border = BorderStroke(1.dp, if (active) AttendanceColors.Navy else Color(0xFFCBD5E1)),
                        ) {
                            Text(
                                label,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (active) Color.White else AttendanceColors.Navy,
                            )
                        }
                    }
                }
                if (activeTopTab == "post_group") {
                    val subOptions = buildList {
                        if (showPostCheckoutTab) add("post_checkout" to "Jam")
                        if (showPostDutyTab) add("post_duty" to "Hari")
                    }
                    if (subOptions.isNotEmpty()) {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            subOptions.forEach { (subId, subLabel) ->
                                val subActive = kind == subId
                                Surface(
                                    onClick = {
                                        kind = subId
                                        postSubKind = subId
                                        feedbackMessage = null
                                    },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (subActive) AttendanceColors.Blue else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, if (subActive) AttendanceColors.Blue else Color(0xFFCBD5E1)),
                                ) {
                                    Text(
                                        subLabel,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        color = if (subActive) Color.White else AttendanceColors.Navy,
                                    )
                                }
                            }
                        }
                    }
                }

                when (kind) {
                    "hours" -> {
                        OutlinedTextField(
                            value = hoursText,
                            onValueChange = { if (it.length <= 5) hoursText = it },
                            label = { Text("Maksimum tambahan waktu (jam, 0.5 - 24)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            "Jam aktual dihitung otomatis dari akhir roster hingga Attendance checkout sesuai cap approval Client PIC.",
                            fontSize = 11.5.sp,
                            color = AttendanceColors.Muted,
                        )
                    }
                    "duty" -> {
                        OutlinedButton(
                            onClick = {
                                val base = dutyDate ?: LocalDate.now()
                                DatePickerDialog(context, { _, y, m, d -> dutyDate = LocalDate.of(y, m + 1, d) }, base.year, base.monthValue - 1, base.dayOfMonth).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Tanggal Duty: ${dutyDate?.format(dateFormatter) ?: "Pilih Tanggal"}")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("addition" to "Penambahan Personel", "replacement" to "Penggantian").forEach { (mKey, mLabel) ->
                                FilterChip(
                                    selected = dutyMode == mKey,
                                    onClick = { dutyMode = mKey },
                                    label = { Text(mLabel, fontSize = 12.sp) },
                                )
                            }
                        }
                    }
                    "post_checkout" -> {
                        val selectedItem = pcCandidates.firstOrNull { it.workDate == selectedPcDate }
                        if (pcCandidates.isEmpty()) {
                            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(pcPolicy.policyName ?: "Lembur Setelah Check-out", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = AttendanceColors.Navy)
                                    Text(pcPolicy.emptyReason ?: "Belum ada catatan check-out melewati akhir jadwal shift yang memenuhi syarat.", fontSize = 11.5.sp, color = AttendanceColors.Muted)
                                }
                            }
                        } else {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pcCandidates.forEach { item ->
                                    val selected = item.workDate == selectedPcDate
                                    Surface(
                                        onClick = { selectedPcDate = item.workDate },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) AttendanceColors.Navy else Color.White,
                                        border = BorderStroke(1.dp, if (selected) AttendanceColors.Navy else Color(0xFFCBD5E1)),
                                    ) {
                                        Text(
                                            "${item.workDate} · ${formatDurationLabel(item.observedMinutes)}",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) Color.White else AttendanceColors.Navy,
                                        )
                                    }
                                }
                            }
                            selectedItem?.let { item ->
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFF1F5F9), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Bukti Kehadiran Aktual", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AttendanceColors.Navy)
                                        Text("Shift: ${item.shiftName ?: "-"} (${item.scheduleStart ?: "-"} - ${item.scheduleEnd ?: "-"})", fontSize = 11.5.sp)
                                        Text("Masuk: ${item.checkinAt ?: "-"} · Pulang: ${item.checkoutAt ?: "-"} · Lebih: ${formatDurationLabel(item.observedMinutes)}", fontSize = 11.5.sp)
                                        if (item.exceedsPolicyMax) {
                                            Text("Melebihi batas cap policy (${formatDurationLabel(item.policyMaximumMinutes)}).", fontSize = 11.sp, color = Color(0xFFD97706))
                                        }
                                        item.blockers.forEach { blk ->
                                            Text(blk, fontSize = 11.sp, color = Color(0xFFDC2626))
                                        }
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = pcConfirmed, onCheckedChange = { pcConfirmed = it })
                                Text("Pekerjaan tambahan ini atas instruksi atasan / PIC Client.", fontSize = 12.sp, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(value = pcByName, onValueChange = { pcByName = it }, label = { Text("Nama pemberi instruksi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = pcByRole, onValueChange = { pcByRole = it }, label = { Text("Jabatan / peran pemberi instruksi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                channelOptions.forEach { (cKey, cLabel) ->
                                    FilterChip(selected = pcChannel == cKey, onClick = { pcChannel = cKey }, label = { Text(cLabel, fontSize = 11.sp) })
                                }
                            }
                        }
                    }
                    "post_duty" -> {
                        val selectedItem = pdCandidates.firstOrNull { it.workDate == selectedPdDate }
                        if (pdCandidates.isEmpty()) {
                            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFF8FAFC), border = BorderStroke(1.dp, Color(0xFFE2E8F0)), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(pdPolicy.policyName ?: "Duty Darurat Susulan", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = AttendanceColors.Navy)
                                    Text(pdPolicy.emptyReason ?: "Belum ada catatan check-in & check-out pada hari Off / tanpa roster yang memenuhi syarat.", fontSize = 11.5.sp, color = AttendanceColors.Muted)
                                }
                            }
                        } else {
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pdCandidates.forEach { item ->
                                    val selected = item.workDate == selectedPdDate
                                    Surface(
                                        onClick = { selectedPdDate = item.workDate },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) AttendanceColors.Navy else Color.White,
                                        border = BorderStroke(1.dp, if (selected) AttendanceColors.Navy else Color(0xFFCBD5E1)),
                                    ) {
                                        Text(
                                            "${item.workDate} · ${formatDurationLabel(item.observedMinutes)}",
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) Color.White else AttendanceColors.Navy,
                                        )
                                    }
                                }
                            }
                            selectedItem?.let { item ->
                                Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFF1F5F9), modifier = Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Bukti Penebalan / Duty Darurat (${item.daySourceLabel ?: "Off"})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = AttendanceColors.Navy)
                                        Text("Masuk: ${item.checkinAt ?: "-"} · Pulang: ${item.checkoutAt ?: "-"} · Net: ${formatDurationLabel(item.observedMinutes)}", fontSize = 11.5.sp)
                                        Text("Toleransi kurang: ${item.dutyShortfallToleranceMinutes} mnt (Cap ${formatDurationLabel(item.dutyMaximumMinutes)})", fontSize = 11.sp, color = AttendanceColors.Muted)
                                        item.blockers.forEach { blk ->
                                            Text(blk, fontSize = 11.sp, color = Color(0xFFDC2626))
                                        }
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("addition" to "Penambahan Personel", "replacement" to "Penggantian").forEach { (mKey, mLabel) ->
                                    FilterChip(selected = pdMode == mKey, onClick = { pdMode = mKey }, label = { Text(mLabel, fontSize = 12.sp) })
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = pdConfirmed, onCheckedChange = { pdConfirmed = it })
                                Text("Bertugas di hari Off / darurat atas perintah PIC Client.", fontSize = 12.sp, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(value = pdByName, onValueChange = { pdByName = it }, label = { Text("Nama pemberi perintah") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = pdByRole, onValueChange = { pdByRole = it }, label = { Text("Jabatan / peran pemberi perintah") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = pdIncidentRef, onValueChange = { pdIncidentRef = it }, label = { Text("Referensi insiden / memo (opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                channelOptions.forEach { (cKey, cLabel) ->
                                    FilterChip(selected = pdChannel == cKey, onClick = { pdChannel = cKey }, label = { Text(cLabel, fontSize = 11.sp) })
                                }
                            }
                        }
                    }
                }

                val showReasonAndSubmit = when (kind) {
                    "post_checkout" -> pcCandidates.isNotEmpty()
                    "post_duty" -> pdCandidates.isNotEmpty()
                    else -> true
                }
                if (showReasonAndSubmit) {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { if (it.length <= 1000) reason = it },
                        label = {
                            Text(
                                when (kind) {
                                    "post_duty" -> "Kronologi penebalan / perintah darurat"
                                    "duty" -> "Alasan duty tambahan"
                                    "post_checkout" -> "Rincian pekerjaan lembur aktual"
                                    else -> "Arahan PIC / alasan lembur"
                                }
                            )
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                feedbackMessage?.let { msg ->
                    Text(
                        msg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isFeedbackError) Color(0xFFDC2626) else Color(0xFF059669),
                    )
                }

                if (showReasonAndSubmit) {
                    Button(
                        enabled = !isSubmitting,
                        onClick = {
                            val cleanReason = reason.trim()
                            val body = JSONObject().put("idempotency_key", UUID.randomUUID().toString())
                            when (kind) {
                                "hours" -> {
                                    val hrs = hoursText.replace(",", ".").toDoubleOrNull()
                                    if (hrs == null || hrs < 0.5 || hrs > 24.0 || cleanReason.isBlank()) {
                                        feedbackMessage = "Isi durasi 0.5 - 24 jam dan alasan lembur."; isFeedbackError = true; return@Button
                                    }
                                    body.put("authorization_type", "hours")
                                        .put("requested_minutes", (hrs * 60).toInt())
                                        .put("reason", cleanReason)
                                }
                                "duty" -> {
                                    val dDate = dutyDate?.toString().orEmpty()
                                    if (dDate.isBlank() || cleanReason.isBlank()) {
                                        feedbackMessage = "Pilih tanggal duty dan isi alasan."; isFeedbackError = true; return@Button
                                    }
                                    body.put("authorization_type", "duty")
                                        .put("work_date", dDate)
                                        .put("duty_mode", dutyMode)
                                        .put("reason", cleanReason)
                                }
                                "post_checkout" -> {
                                    val cand = pcCandidates.firstOrNull { it.workDate == selectedPcDate }
                                    if (cand == null || !cand.eligible || !pcConfirmed || pcByName.isBlank() || pcByRole.isBlank() || cleanReason.isBlank()) {
                                        feedbackMessage = "Pilih tanggal eligible, centang konfirmasi, dan lengkapi pemberi instruksi serta alasan."; isFeedbackError = true; return@Button
                                    }
                                    body.put("authorization_type", "hours")
                                        .put("approval_timing", "post_checkout")
                                        .put("work_date", cand.workDate)
                                        .put("employee_instruction_confirmed", true)
                                        .put("instructed_by_name", pcByName.trim())
                                        .put("instructed_by_role", pcByRole.trim())
                                        .put("instruction_channel", pcChannel)
                                        .put("reason", cleanReason)
                                }
                                "post_duty" -> {
                                    val cand = pdCandidates.firstOrNull { it.workDate == selectedPdDate }
                                    if (cand == null || !cand.eligible || !pdConfirmed || pdByName.isBlank() || pdByRole.isBlank() || cleanReason.isBlank()) {
                                        feedbackMessage = "Pilih tanggal eligible, centang konfirmasi, dan lengkapi pemberi perintah serta kronologi."; isFeedbackError = true; return@Button
                                    }
                                    body.put("authorization_type", "duty")
                                        .put("approval_timing", "post_checkout")
                                        .put("work_date", cand.workDate)
                                        .put("duty_mode", pdMode)
                                        .put("employee_instruction_confirmed", true)
                                        .put("instructed_by_name", pdByName.trim())
                                        .put("instructed_by_role", pdByRole.trim())
                                        .put("instruction_channel", pdChannel)
                                        .put("reason", cleanReason)
                                    if (pdIncidentRef.isNotBlank()) body.put("incident_reference", pdIncidentRef.trim())
                                }
                            }
                            isSubmitting = true
                            feedbackMessage = null
                            scope.launch {
                                val res = withContext(Dispatchers.IO) {
                                    runtime.auth.authorized(accountReference) {
                                        runtime.api.employeeRequest("POST", "/overtime/authorizations", body, it.accessToken, it.deviceSessionId)
                                    }
                                }
                                isSubmitting = false
                                when (res) {
                                    is MobileResult.Success -> {
                                        reason = ""
                                        feedbackMessage = "Pengajuan overtime terkirim."
                                        isFeedbackError = false
                                        loadAll()
                                        onSubmitted()
                                    }
                                    is MobileResult.Failure -> {
                                        feedbackMessage = res.error.message
                                        isFeedbackError = true
                                    }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AttendanceColors.Navy),
                    ) {
                        Text(if (isSubmitting) "Mengirim..." else "Kirim Pengajuan", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (showHistory) {
            AttendancePanel {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Riwayat Otorisasi Overtime", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = AttendanceColors.Navy)
                    OvertimeHistoryList(
                        history = history,
                        accountReference = accountReference,
                        onReload = { loadAll() },
                    )
                }
            }
        }
    }
}

@Composable
internal fun OvertimeHistoryList(
    history: List<OvertimeAuthorizationItem>?,
    accountReference: String,
    onReload: () -> Unit,
) {
    val appContext = LocalContext.current.applicationContext
    val runtime = remember { MobileRuntime.from(appContext) }
    val scope = rememberCoroutineScope()
    val list = history
    if (list == null) {
        Text("Memuat riwayat overtime...", fontSize = 12.sp, color = AttendanceColors.Muted)
    } else if (list.isEmpty()) {
        Text("Belum ada pengajuan otorisasi overtime.", fontSize = 12.sp, color = AttendanceColors.Muted)
    } else {
        list.forEach { item ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        val kindTitle = when {
                            item.authorizationType == "duty" && item.approvalTiming == "post_checkout" -> "Setelah Check-out · Hari"
                            item.authorizationType == "duty" -> "Hari"
                            item.approvalTiming == "post_checkout" -> "Setelah Check-out · Jam"
                            else -> "Jam"
                        }
                        Text("${item.workDate} · $kindTitle", fontWeight = FontWeight.Bold, fontSize = 12.5.sp, color = AttendanceColors.Navy)
                        val badgeColor = when (item.status.uppercase()) {
                            "APPROVED" -> Color(0xFF059669)
                            "REJECTED" -> Color(0xFFDC2626)
                            "CANCELLED" -> Color(0xFF64748B)
                            else -> Color(0xFFD97706)
                        }
                        Text(item.status.uppercase(), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = badgeColor)
                    }
                    val durText = buildString {
                        if (item.requestedMinutes > 0) append("Diajukan: ${formatDurationLabel(item.requestedMinutes)}")
                        item.approvedMinutes?.let { if (it > 0) append(" · Disetujui: ${formatDurationLabel(it)}") }
                    }
                    if (durText.isNotBlank()) Text(durText, fontSize = 11.5.sp, color = AttendanceColors.Navy)
                    item.reason?.let { Text(it, fontSize = 11.5.sp, color = AttendanceColors.Muted) }
                    item.rejectionReason?.let { Text("Alasan tolak: $it", fontSize = 11.sp, color = Color(0xFFDC2626)) }
                    if (item.canCancel) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    val res = withContext(Dispatchers.IO) {
                                        runtime.auth.authorized(accountReference) {
                                            runtime.api.employeeRequest("POST", "/overtime/authorizations/${item.id}/cancel", JSONObject(), it.accessToken, it.deviceSessionId)
                                        }
                                    }
                                    if (res is MobileResult.Success) onReload()
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text("Batalkan Pengajuan", fontSize = 11.5.sp, color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
