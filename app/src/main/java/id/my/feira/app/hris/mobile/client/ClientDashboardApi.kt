package id.my.feira.app.hris.mobile.client

import id.my.feira.app.hris.mobile.BuildConfig
import id.my.feira.app.hris.mobile.auth.MobileApiError
import id.my.feira.app.hris.mobile.auth.MobileResult
import id.my.feira.app.hris.mobile.auth.flatMap
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ClientDashboardApi {
    private val baseUrl = BuildConfig.HRIS_BASE_URL.trimEnd('/') + "/api/v1/mobile"

    fun fetchDashboard(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int? = null,
    ): MobileResult<ClientDashboardState> {
        val query = if (siteId != null && siteId > 0) "?site_id=$siteId" else ""
        return requestJson("GET", "/client/dashboard$query", accessToken, deviceSessionId, null).flatMap { root ->
            MobileResult.Success(parseDashboardState(root.optJSONObject("data") ?: JSONObject()))
        }
    }

    fun fetchAttendanceRange(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        fromDate: String,
        toDate: String,
    ): MobileResult<List<ClientAttendanceRangeItem>> {
        val f = URLEncoder.encode(fromDate, "UTF-8")
        val t = URLEncoder.encode(toDate, "UTF-8")
        return requestJson(
            "GET",
            "/client/attendance/range?site_id=$siteId&from=$f&to=$t",
            accessToken,
            deviceSessionId,
            null,
        ).flatMap { root ->
            val arr = root.optJSONObject("data")?.optJSONArray("items") ?: JSONArray()
            MobileResult.Success((0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                ClientAttendanceRangeItem(
                    employee = o.optString("employee", o.optString("name", "-")),
                    date = o.optString("date", o.optString("work_date", "-")),
                    time = o.optString("time", o.optString("check_time", "-")),
                    action = o.optString("action", o.optString("event_type", "-")),
                    method = o.optString("method", "-"),
                    riskLevel = o.optString("risk_level", "low"),
                    riskScore = o.optInt("risk_score", 0),
                )
            })
        }
    }

    fun updateSite(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        name: String,
        timezone: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        notes: String,
    ): MobileResult<String> {
        val body = JSONObject().apply {
            put("site_id", siteId)
            put("name", name)
            put("timezone", timezone)
            put("latitude", latitude)
            put("longitude", longitude)
            put("radius_meters", radiusMeters)
            put("notes", notes)
        }
        return requestJson("POST", "/client/site/update", accessToken, deviceSessionId, body).flatMap { root ->
            MobileResult.Success(root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "Site berhasil diperbarui." })
        }
    }

    fun createEmployee(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        employeeNumber: String,
        name: String,
        email: String,
        noHp: String,
        address: String,
        gender: String,
        statusNikah: String,
        startDate: String,
        jobTitle: String,
        endDate: String = "",
        notes: String = "",
    ): MobileResult<String> {
        val body = JSONObject().apply {
            put("site_id", siteId)
            put("employee_number", employeeNumber)
            put("name", name)
            put("email", email)
            put("no_hp", noHp)
            put("address", address)
            put("gender", gender)
            put("status_nikah", statusNikah)
            put("start_date", startDate)
            put("job_title", jobTitle)
            if (endDate.isNotBlank()) put("end_date", endDate)
            if (notes.isNotBlank()) put("notes", notes)
            put("status", "ACTIVE")
        }
        return requestJson("POST", "/client/employees/create", accessToken, deviceSessionId, body).flatMap { root ->
            MobileResult.Success(root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "Pegawai berhasil ditambahkan." })
        }
    }

    fun createClientUser(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        name: String,
        email: String,
        role: String,
        password: String,
    ): MobileResult<String> {
        val body = JSONObject().apply {
            put("site_id", siteId)
            put("name", name)
            put("email", email)
            put("role", role)
            put("password", password)
        }
        return requestJson("POST", "/client/users/create", accessToken, deviceSessionId, body).flatMap { root ->
            MobileResult.Success(root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "User client berhasil ditambahkan." })
        }
    }

    fun toggleClientUser(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        userId: Int,
    ): MobileResult<String> {
        val body = JSONObject().apply { put("site_id", siteId) }
        return requestJson("POST", "/client/users/$userId/toggle", accessToken, deviceSessionId, body).flatMap { root ->
            MobileResult.Success(root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "Status user diperbarui." })
        }
    }

    fun changePassword(
        accessToken: String,
        deviceSessionId: String,
        currentPassword: String,
        newPassword: String,
    ): MobileResult<String> {
        val body = JSONObject().apply {
            put("current_password", currentPassword)
            put("new_password", newPassword)
        }
        return requestJson("POST", "/client/password/change", accessToken, deviceSessionId, body).flatMap { root ->
            MobileResult.Success(root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "Password berhasil diperbarui." })
        }
    }

    fun saveCapabilities(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        effectiveFrom: String,
        capabilities: Map<String, Boolean>,
        expectedRevision: Int?,
    ): MobileResult<Pair<String, Int?>> {
        val capsJson = JSONObject()
        capabilities.forEach { (k, v) -> capsJson.put(k, v) }
        val body = JSONObject().apply {
            put("scope_type", "SITE")
            put("site_id", siteId)
            put("effective_from", effectiveFrom)
            put("capabilities", capsJson)
            if (expectedRevision != null) {
                put("expected_revision", expectedRevision)
            }
        }
        return requestJson("POST", "/client/capabilities", accessToken, deviceSessionId, body).flatMap { root ->
            val data = root.optJSONObject("data") ?: JSONObject()
            val msg = data.optString("message").ifBlank { "Employee Capability site berhasil diperbarui." }
            val rev = if (data.has("revision") && !data.isNull("revision")) data.optInt("revision") else null
            MobileResult.Success(msg to rev)
        }
    }

    fun fetchOvertimeInbox(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        statusFilter: String? = null,
    ): MobileResult<ClientOvertimeInbox> {
        val statusPart = if (!statusFilter.isNullOrBlank()) "&status=${URLEncoder.encode(statusFilter, "UTF-8")}" else ""
        return requestJson("GET", "/client/overtime/inbox?site_id=$siteId$statusPart", accessToken, deviceSessionId, null).flatMap { root ->
            val data = root.optJSONObject("data") ?: JSONObject()
            val sumObj = data.optJSONObject("summary") ?: JSONObject()
            val summary = ClientOvertimeSummary(
                pendingCount = sumObj.optInt("pending_count", 0),
                approvedCount = sumObj.optInt("approved_count", 0),
                rejectedCount = sumObj.optInt("rejected_count", 0),
                totalMinutes = sumObj.optInt("total_minutes", 0),
            )
            val items = mutableListOf<ClientOvertimeItem>()
            val authArr = data.optJSONArray("authorizations") ?: JSONArray()
            for (i in 0 until authArr.length()) {
                authArr.optJSONObject(i)?.let { items.add(parseOvertimeAuthorization(it)) }
            }
            val reqArr = data.optJSONArray("requests") ?: JSONArray()
            for (i in 0 until reqArr.length()) {
                reqArr.optJSONObject(i)?.let { items.add(parseOvertimeRequest(it)) }
            }
            MobileResult.Success(ClientOvertimeInbox(summary = summary, items = items))
        }
    }

    fun decideOvertime(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        kind: String,
        itemId: Int,
        decision: String,
        note: String? = null,
        dutyTargetEmployeeId: Int? = null,
        dutyShiftId: Int? = null,
    ): MobileResult<String> {
        val body = JSONObject().apply {
            if (siteId > 0) put("site_id", siteId)
            put("decision", decision)
            if (!note.isNullOrBlank()) put("note", note.trim())
            if (dutyTargetEmployeeId != null && dutyTargetEmployeeId > 0) put("duty_target_employee_id", dutyTargetEmployeeId)
            if (dutyShiftId != null && dutyShiftId > 0) put("duty_shift_id", dutyShiftId)
        }
        return requestJson("POST", "/client/overtime/$kind/$itemId/decision", accessToken, deviceSessionId, body).flatMap { root ->
            val data = root.optJSONObject("data") ?: JSONObject()
            MobileResult.Success(data.optString("message").ifBlank { "Keputusan lembur berhasil disimpan." })
        }
    }

    fun updateEmployee(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        employeeId: Int,
        employeeNumber: String,
        name: String,
        email: String,
        noHp: String,
        address: String,
        gender: String,
        statusNikah: String,
        notes: String,
    ): MobileResult<String> {
        val body = JSONObject().apply {
            put("site_id", siteId)
            put("employee_number", employeeNumber)
            put("name", name)
            put("email", email)
            put("no_hp", noHp)
            put("address", address)
            put("gender", gender)
            put("status_nikah", statusNikah)
            put("notes", notes)
        }
        return requestJson("POST", "/client/employees/$employeeId/update", accessToken, deviceSessionId, body).flatMap { root ->
            MobileResult.Success(root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "Data pegawai berhasil diperbarui." })
        }
    }

    fun saveTheme(
        accessToken: String,
        deviceSessionId: String,
        theme: String,
    ): MobileResult<String> {
        val body = JSONObject().apply { put("theme", theme) }
        return requestJson("POST", "/client/theme", accessToken, deviceSessionId, body).flatMap { root ->
            MobileResult.Success(root.optJSONObject("data")?.optCleanStr("theme") ?: theme)
        }
    }

    fun downloadAttendanceCsv(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        mode: String,
        fromDate: String = "",
        toDate: String = "",
        month: String = "",
    ): MobileResult<Pair<String, ByteArray>> {
        val sb = StringBuilder("/client/attendance/csv?site_id=$siteId&mode=${URLEncoder.encode(mode, "UTF-8")}")
        if (fromDate.isNotBlank()) sb.append("&from=${URLEncoder.encode(fromDate, "UTF-8")}")
        if (toDate.isNotBlank()) sb.append("&to=${URLEncoder.encode(toDate, "UTF-8")}")
        if (month.isNotBlank()) sb.append("&month=${URLEncoder.encode(month, "UTF-8")}")
        return requestBinaryGet(sb.toString(), accessToken, deviceSessionId, "attendance-$siteId.csv")
    }

    fun fetchPatrolOverview(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        routeId: Int? = null,
        dateStart: String = "",
        dateEnd: String = "",
        category: String = "all",
        scope: String = "all",
    ): MobileResult<ClientPatrolOverview> {
        val sb = StringBuilder("/client/patrol/overview?site_id=$siteId")
        if (routeId != null && routeId > 0) sb.append("&route_id=$routeId")
        if (dateStart.isNotBlank()) sb.append("&date_start=${URLEncoder.encode(dateStart, "UTF-8")}")
        if (dateEnd.isNotBlank()) sb.append("&date_end=${URLEncoder.encode(dateEnd, "UTF-8")}")
        if (category.isNotBlank() && category != "all") sb.append("&category=${URLEncoder.encode(category, "UTF-8")}")
        if (scope.isNotBlank() && scope != "all") sb.append("&scope=${URLEncoder.encode(scope, "UTF-8")}")
        return requestJson("GET", sb.toString(), accessToken, deviceSessionId, null).flatMap { root ->
            val data = root.optJSONObject("data") ?: JSONObject()
            val gt = data.optJSONObject("guard_tour")
            val setup = gt?.optJSONObject("setup")
            val routeObj = setup?.optJSONObject("route") ?: gt?.optJSONObject("route") ?: gt?.optJSONObject("active_route")
            val routesArr = setup?.optJSONArray("routes") ?: gt?.optJSONArray("routes") ?: JSONArray()
            val routes = (0 until routesArr.length()).mapNotNull { i ->
                val r = routesArr.optJSONObject(i) ?: return@mapNotNull null
                val id = r.optInt("id", 0)
                if (id <= 0) return@mapNotNull null
                ClientPatrolRouteOption(
                    id = id,
                    name = r.optCleanStr("name") ?: "Guard Tour Route",
                    scanMode = r.optCleanStr("scan_mode") ?: "qr",
                    requireGps = r.optBoolean("require_gps", false),
                    requireSelfie = r.optBoolean("require_selfie", false),
                    strictMode = r.optBoolean("strict_mode", false),
                    roundsPerShift = r.optInt("rounds_per_shift", 1),
                    checkpointCount = r.optInt("checkpoint_count", 0),
                )
            }
            val cpArr = setup?.optJSONArray("checkpoints") ?: gt?.optJSONArray("checkpoints") ?: JSONArray()
            val checkpoints = (0 until cpArr.length()).mapNotNull { i ->
                val c = cpArr.optJSONObject(i) ?: return@mapNotNull null
                ClientPatrolCheckpoint(
                    id = c.optInt("id"),
                    name = c.optCleanStr("nama") ?: c.optString("name", "Checkpoint"),
                    sequenceOrder = c.optInt("urutan", c.optInt("sequence_order", i + 1)),
                    status = c.optString("status", if (c.optBoolean("scanned_today", false)) "scanned" else "ready"),
                    scanMode = c.optCleanStr("scan_mode") ?: "qr",
                    markerValue = c.optCleanStr("marker_value") ?: c.optCleanStr("qr_code") ?: c.optCleanStr("nfc_tag") ?: "",
                    latitude = if (c.has("latitude") && !c.isNull("latitude")) c.optDouble("latitude") else null,
                    longitude = if (c.has("longitude") && !c.isNull("longitude")) c.optDouble("longitude") else null,
                    radiusMeters = if (c.has("radius_meters") && !c.isNull("radius_meters")) c.optInt("radius_meters") else null,
                )
            }
            val monArr = gt?.optJSONObject("monitoring")?.optJSONArray("rows") ?: JSONArray()
            val monitoringRows = (0 until monArr.length()).mapNotNull { i ->
                val m = monArr.optJSONObject(i) ?: return@mapNotNull null
                ClientPatrolMonitoringItem(
                    sessionId = m.optInt("session_id"),
                    employeeName = m.optCleanStr("employee_name") ?: m.optString("employee_email", "-"),
                    status = m.optCleanStr("status") ?: "incomplete",
                    statusLabel = m.optCleanStr("status_label") ?: "Terhenti",
                    completedCheckpoints = m.optInt("completed_checkpoints", 0),
                    totalCheckpoints = m.optInt("total_checkpoints", 0),
                    startedAt = m.optCleanStr("started_at") ?: "",
                )
            }
            val poSum = data.optJSONObject("patrol_ops_summary") ?: JSONObject()
            val evArr = data.optJSONArray("patrol_ops_events") ?: JSONArray()
            val events = (0 until evArr.length()).mapNotNull { i ->
                val e = evArr.optJSONObject(i) ?: return@mapNotNull null
                ClientPatrolOpsEvent(
                    id = e.optInt("id"),
                    category = e.optString("category", "activity"),
                    severity = e.optString("severity", "low"),
                    status = e.optString("status", "open"),
                    employeeName = e.optString("employee_name", "-"),
                    note = e.optString("note", "-"),
                    createdAt = e.optString("created_at", ""),
                    eventType = e.optCleanStr("event_type") ?: "",
                    isEmergency = e.optBoolean("is_emergency", false),
                    slaStatus = e.optCleanStr("sla_status") ?: "",
                    direction = e.optCleanStr("direction") ?: "",
                    vehiclePlate = e.optCleanStr("vehicle_plate") ?: "",
                    vehicleType = e.optCleanStr("vehicle_type") ?: "",
                    gpsAccuracy = e.optCleanStr("gps_accuracy") ?: "",
                    acknowledgedAt = e.optCleanStr("acknowledged_at") ?: "",
                    resolvedAt = e.optCleanStr("resolved_at") ?: "",
                    responseMinutes = if (e.has("response_minutes") && !e.isNull("response_minutes")) e.optDouble("response_minutes") else null,
                    resolutionMinutes = if (e.has("resolution_minutes") && !e.isNull("resolution_minutes")) e.optDouble("resolution_minutes") else null,
                    supervisorNote = e.optCleanStr("supervisor_note") ?: "",
                )
            }
            MobileResult.Success(
                ClientPatrolOverview(
                    guardTourEnabled = data.optBoolean("guard_tour_enabled", false),
                    patrolOpsEnabled = data.optBoolean("patrol_ops_enabled", false),
                    routeId = if (routeObj != null && routeObj.has("id") && !routeObj.isNull("id")) routeObj.optInt("id").takeIf { it > 0 } else null,
                    routeName = routeObj?.optCleanStr("name"),
                    scanMode = routeObj?.optCleanStr("scan_mode") ?: "qr",
                    requireGps = routeObj?.optBoolean("require_gps", false) ?: false,
                    requireSelfie = routeObj?.optBoolean("require_selfie", false) ?: false,
                    strictMode = routeObj?.optBoolean("strict_mode", false) ?: false,
                    roundsPerShift = routeObj?.optInt("rounds_per_shift", 1) ?: 1,
                    checkpointsCount = setup?.optInt("checkpoint_count", checkpoints.size) ?: checkpoints.size,
                    checkpointLimit = setup?.optInt("checkpoint_limit", 0) ?: 0,
                    scansToday = gt?.optInt("scans_today", monitoringRows.sumOf { it.completedCheckpoints }) ?: 0,
                    routes = routes,
                    checkpoints = checkpoints,
                    monitoringRows = monitoringRows,
                    totalEvents = poSum.optInt("total", events.size),
                    openEvents = poSum.optInt("open", 0),
                    criticalEvents = poSum.optInt("critical_open", 0),
                    lateSlaCount = poSum.optInt("late_sla_count", 0),
                    inProgressEvents = poSum.optInt("in_progress", 0),
                    resolvedEvents = poSum.optInt("resolved", 0),
                    events = events,
                ),
            )
        }
    }

    fun downloadPatrolCsv(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        dateStart: String = "",
        dateEnd: String = "",
        category: String = "all",
        scope: String = "all",
    ): MobileResult<Pair<String, ByteArray>> {
        val sb = StringBuilder("/client/patrol/overview?site_id=$siteId&format=csv")
        if (dateStart.isNotBlank()) sb.append("&date_start=${URLEncoder.encode(dateStart, "UTF-8")}")
        if (dateEnd.isNotBlank()) sb.append("&date_end=${URLEncoder.encode(dateEnd, "UTF-8")}")
        if (category.isNotBlank() && category != "all") sb.append("&category=${URLEncoder.encode(category, "UTF-8")}")
        if (scope.isNotBlank() && scope != "all") sb.append("&scope=${URLEncoder.encode(scope, "UTF-8")}")
        return requestBinaryGet(sb.toString(), accessToken, deviceSessionId, "patrol-ops-$siteId.csv")
    }

    fun downloadPatrolQrPdf(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        routeId: Int,
    ): MobileResult<Pair<String, ByteArray>> =
        requestBinaryGet(
            "/client/patrol/routes/$routeId/qr-pdf?site_id=$siteId",
            accessToken,
            deviceSessionId,
            "guard-tour-qr-route-$routeId.pdf",
        )

    fun fetchPayrollStatus(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
    ): MobileResult<List<ClientPayrollPeriodItem>> {
        return requestJson("GET", "/client/payroll/status?site_id=$siteId", accessToken, deviceSessionId, null).flatMap { root ->
            val arr = root.optJSONObject("data")?.optJSONArray("periods") ?: JSONArray()
            MobileResult.Success((0 until arr.length()).mapNotNull { i ->
                val p = arr.optJSONObject(i) ?: return@mapNotNull null
                ClientPayrollPeriodItem(
                    id = p.optInt("id"),
                    periodStart = p.optString("period_start", "-"),
                    periodEnd = p.optString("period_end", "-"),
                    timesheetStatus = p.optString("timesheet_status", "open"),
                    overtimeStatus = p.optString("overtime_status", "open"),
                    lockedAt = p.optCleanStr("locked_at"),
                    employeeCount = p.optInt("employee_count", 0),
                    approvedTimesheetCount = p.optInt("approved_timesheet_count", 0),
                    approvedOvertimeMinutes = p.optInt("approved_overtime_minutes", 0),
                    pendingOvertimeCount = p.optInt("pending_overtime_count", 0),
                    payrollReady = p.optBoolean("payroll_ready", false),
                )
            })
        }
    }

    fun fetchTimesheets(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        statusFilter: String? = null,
    ): MobileResult<List<ClientTimesheetItem>> {
        val statusPart = if (!statusFilter.isNullOrBlank()) "&status=${URLEncoder.encode(statusFilter, "UTF-8")}" else ""
        return requestJson("GET", "/client/timesheets?site_id=$siteId$statusPart", accessToken, deviceSessionId, null).flatMap { root ->
            val arr = root.optJSONObject("data")?.optJSONArray("items") ?: JSONArray()
            MobileResult.Success((0 until arr.length()).mapNotNull { i ->
                val t = arr.optJSONObject(i) ?: return@mapNotNull null
                val sum = t.optJSONObject("summary") ?: JSONObject()
                val actions = t.optJSONObject("allowed_actions") ?: JSONObject()
                ClientTimesheetItem(
                    id = t.optInt("id"),
                    employeeName = t.optCleanStr("employee_name") ?: t.optCleanStr("employee_email") ?: "Employee",
                    employeeNip = t.optCleanStr("employee_nip") ?: "-",
                    periodStart = t.optString("period_start", "-"),
                    periodEnd = t.optString("period_end", "-"),
                    status = t.optString("status", "draft"),
                    lockedAt = t.optCleanStr("locked_at"),
                    presentDays = sum.optInt("present_days", sum.optInt("hadir", 0)),
                    netWorkMinutes = sum.optInt("net_work_minutes", 0),
                    canApprove = actions.optBoolean("approve", false),
                    canReject = actions.optBoolean("reject", false),
                    approvalRoutingActive = actions.optBoolean("approval_routing_active", false),
                )
            })
        }
    }

    fun decideTimesheet(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        timesheetId: Int,
        decision: String,
        note: String? = null,
    ): MobileResult<String> {
        val body = JSONObject().apply {
            if (siteId > 0) put("site_id", siteId)
            if (!note.isNullOrBlank()) put("note", note.trim())
        }
        return requestJson("POST", "/client/timesheets/$timesheetId/$decision", accessToken, deviceSessionId, body).flatMap { root ->
            val data = root.optJSONObject("data") ?: JSONObject()
            MobileResult.Success(data.optString("message").ifBlank { "Keputusan timesheet disimpan." })
        }
    }

    private fun requestBinaryGet(
        path: String,
        accessToken: String,
        deviceSessionId: String,
        defaultFilename: String,
    ): MobileResult<Pair<String, ByteArray>> = try {
        val conn = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "*/*")
            setRequestProperty("X-Mobile-API-Version", "1")
            setRequestProperty("X-Mobile-Platform", "android")
            setRequestProperty("X-Mobile-App-Version", BuildConfig.VERSION_NAME)
            setRequestProperty("X-Mobile-Build", BuildConfig.VERSION_CODE.toString())
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("X-Mobile-Device-Session-ID", deviceSessionId)
        }
        val code = conn.responseCode
        if (code in 200..299) {
            val disposition = conn.getHeaderField("Content-Disposition").orEmpty()
            val extracted = Regex("""filename="?([^";]+)"?""", RegexOption.IGNORE_CASE)
                .find(disposition)
                ?.groupValues
                ?.getOrNull(1)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: defaultFilename
            val bytes = conn.inputStream?.use { it.readBytes() } ?: ByteArray(0)
            conn.disconnect()
            MobileResult.Success(extracted to bytes)
        } else {
            val text = try {
                conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            } finally {
                conn.disconnect()
            }
            val json = runCatching { JSONObject(text) }.getOrNull() ?: JSONObject()
            val errObj = json.optJSONObject("error")
            val errCode = errObj?.optString("code")?.takeIf { it.isNotBlank() }
                ?: if (code == 401) "INVALID_ACCESS_TOKEN" else "HTTP_$code"
            val errMsg = errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: "Gagal mengunduh file ($code)."
            MobileResult.Failure(MobileApiError(errCode, errMsg, retryable = code in 500..599))
        }
    } catch (e: Exception) {
        MobileResult.Failure(
            MobileApiError(
                code = "NETWORK_ERROR",
                message = e.message?.takeIf { it.isNotBlank() } ?: "Gagal terhubung ke server.",
                retryable = true,
            ),
        )
    }

    private fun requestJson(
        method: String,
        path: String,
        accessToken: String,
        deviceSessionId: String,
        body: JSONObject?,
    ): MobileResult<JSONObject> = try {
        val conn = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-Mobile-API-Version", "1")
            setRequestProperty("X-Mobile-Platform", "android")
            setRequestProperty("X-Mobile-App-Version", BuildConfig.VERSION_NAME)
            setRequestProperty("X-Mobile-Build", BuildConfig.VERSION_CODE.toString())
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("X-Mobile-Device-Session-ID", deviceSessionId)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = try {
            stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            conn.disconnect()
        }
        val json = runCatching { JSONObject(text) }.getOrNull() ?: JSONObject()
        if (code in 200..299 && json.optBoolean("ok", true)) {
            MobileResult.Success(json)
        } else {
            val errObj = json.optJSONObject("error")
            val errCode = errObj?.optString("code")?.takeIf { it.isNotBlank() }
                ?: if (code == 401) "INVALID_ACCESS_TOKEN" else "HTTP_$code"
            val errMsg = errObj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: "Permintaan gagal ($code)."
            MobileResult.Failure(MobileApiError(errCode, errMsg, retryable = code in 500..599))
        }
    } catch (e: Exception) {
        MobileResult.Failure(
            MobileApiError(
                code = "NETWORK_ERROR",
                message = e.message?.takeIf { it.isNotBlank() } ?: "Gagal terhubung ke server.",
                retryable = true,
            ),
        )
    }

    private fun parseDashboardState(data: JSONObject): ClientDashboardState {
        val clientObj = data.optJSONObject("client") ?: JSONObject()
        val picObj = data.optJSONObject("client_pic")
        val siteObj = data.optJSONObject("site")
        val policyObj = data.optJSONObject("dashboard_policy") ?: JSONObject()
        val kpiObj = data.optJSONObject("kpis") ?: JSONObject()
        val capEffObj = data.optJSONObject("capability_effective") ?: JSONObject()
        val capValues = capEffObj.optJSONObject("capabilities") ?: JSONObject()
        val contractObj = data.optJSONObject("contract")

        return ClientDashboardState(
            today = data.optString("today"),
            tenantName = data.optString("tenant_name", "PT. Group Mitra Indonesia").ifBlank { "PT. Group Mitra Indonesia" },
            mustChangePassword = data.optBoolean("must_change_password", false),
            clientTheme = data.optCleanStr("client_theme") ?: "light",
            clientPic = picObj?.let {
                ClientPicInfo(
                    name = it.optString("name", "").trim(),
                    title = it.optString("title", "Client PIC").ifBlank { "Client PIC" },
                    email = it.optString("email", "").trim(),
                    phone = it.optString("phone", "").trim(),
                )
            },
            clientName = clientObj.optString("name", "Client"),
            clientLegalName = clientObj.optString("legal_name", ""),
            clientAddress = clientObj.optString("address", ""),
            site = siteObj?.let(::parseSite),
            availableSites = parseSiteList(data.optJSONArray("available_sites")),
            policy = ClientDashboardPolicy(
                editSite = policyObj.optBoolean("edit_site", true),
                tambahPegawai = policyObj.optBoolean("tambah_pegawai", true),
                editPolicy = policyObj.optBoolean("edit_policy", true),
                izinKehadiran = policyObj.optBoolean("izin_kehadiran", true),
                izinOvertime = policyObj.optBoolean("izin_overtime", false),
                timesheetReview = policyObj.optBoolean("timesheet_review", true),
                reportKehadiran = true,
                multisiteRollup = policyObj.optBoolean("multisite_rollup", true),
                rosterCoverage = policyObj.optBoolean("roster_coverage", true),
                attendanceForensics = policyObj.optBoolean("attendance_forensics", true),
                commercialHub = policyObj.optBoolean("commercial_hub", true),
                executiveScorecard = policyObj.optBoolean("executive_scorecard", true),
                patrolOps = policyObj.optBoolean("patrol_ops", false),
                guardTour = policyObj.optBoolean("guard_tour", false),
                auditLog = policyObj.optBoolean("audit_log", true),
                manageClientUsers = policyObj.optBoolean("manage_client_users", true),
                payroll = policyObj.optBoolean("payroll", false),
            ),
            canManageSite = data.optBoolean("can_manage_site", false),
            canManagePolicies = data.optBoolean("can_manage_policies", false),
            canAddEmployees = data.optBoolean("can_add_employees", false),
            canAddClientUsers = data.optBoolean("can_add_client_users", true),
            advancedReportingEnabled = data.optBoolean("advanced_reporting_enabled", false),
            kpis = ClientKpis(
                totalEmployees = kpiObj.optInt("total_employees"),
                presentToday = kpiObj.optInt("present_today"),
                lateToday = kpiObj.optInt("late_today"),
                absentToday = kpiObj.optInt("absent_today"),
                leaveSakit = kpiObj.optInt("leave_sakit"),
                leaveIzin = kpiObj.optInt("leave_izin"),
                leavePending = kpiObj.optInt("leave_pending"),
                overtimePending = kpiObj.optInt("overtime_pending"),
                onTimeRate = kpiObj.optInt("on_time_rate"),
            ),
            absentEmployees = parseAbsentEmployees(data.optJSONArray("absent_employees")),
            employees = parseEmployees(data.optJSONArray("employees")),
            attendanceRecords = parseAttendance(data.optJSONArray("attendance_records")),
            clientUsers = parseClientUsers(data.optJSONArray("client_users")),
            contract = contractObj?.let {
                ClientContractInfo(
                    contractNo = it.optString("contract_no", "-"),
                    startDate = it.optString("start_date", "-"),
                    endDate = it.optString("end_date", "-"),
                    noticePeriodDays = it.optInt("notice_period_days", 30),
                    slaSummary = it.optString("sla_summary", ""),
                )
            },
            billingSummary = data.optJSONObject("billing_summary")?.let {
                ClientBillingSummaryInfo(
                    billingType = it.optString("billing_type", ""),
                    unitCount = it.optInt("unit_count", 0),
                    calculatedAmount = it.optDouble("calculated_amount", 0.0),
                )
            },
            siteRollup = parseSiteRollup(data.optJSONArray("site_rollup")),
            siteRosterToday = parseRosterToday(data.optJSONArray("site_roster_today")),
            siteCoverageToday = parseCoverageToday(data.optJSONArray("site_coverage_today")),
            siteLeaves = parseLeaves(data.optJSONArray("site_leaves")),
            overtimeMonthSummary = data.optJSONObject("overtime_month_summary")?.let {
                ClientOvertimeMonthSummary(
                    approvedMinutes = it.optInt("approved_minutes", 0),
                    pendingMinutes = it.optInt("pending_minutes", 0),
                    approvedCount = it.optInt("approved_count", 0),
                    pendingCount = it.optInt("pending_count", 0),
                )
            } ?: ClientOvertimeMonthSummary(),
            clientAuditLogs = parseAuditLogs(data.optJSONArray("client_audit_logs")),
            capabilities = parseCapabilities(data.optJSONArray("capability_catalog"), capValues),
            capabilityRevision = if (capEffObj.has("revision") && !capEffObj.isNull("revision")) capEffObj.optInt("revision") else null,
        )
    }

    private fun parseSite(obj: JSONObject): ClientSiteInfo = ClientSiteInfo(
        id = obj.optInt("id"),
        name = obj.optString("name", "-"),
        timezone = obj.optString("timezone", "Asia/Jakarta"),
        latitude = if (obj.has("latitude") && !obj.isNull("latitude")) obj.optDouble("latitude") else null,
        longitude = if (obj.has("longitude") && !obj.isNull("longitude")) obj.optDouble("longitude") else null,
        radiusMeters = obj.optInt("radius_meters", 100),
        notes = obj.optString("notes", ""),
    )

    private fun parseSiteList(arr: JSONArray?): List<ClientSiteInfo> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let(::parseSite) }
    }

    private fun parseAbsentEmployees(arr: JSONArray?): List<ClientAbsentEmployeeItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ClientAbsentEmployeeItem(
                employee = o.optString("employee", "-"),
                note = o.optString("note", "tidak ada info"),
            )
        }
    }

    private fun parseEmployees(arr: JSONArray?): List<ClientEmployeeItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ClientEmployeeItem(
                id = o.optInt("id"),
                name = o.optString("name", "-"),
                email = o.optString("email", ""),
                employeeNumber = o.optString("employee_number", ""),
                noHp = o.optString("no_hp", ""),
                address = o.optString("address", ""),
                gender = o.optString("gender", ""),
                statusNikah = o.optString("status_nikah", ""),
                notes = o.optString("notes", ""),
                isActive = o.optBoolean("is_active", true),
            )
        }
    }

    private fun parseAttendance(arr: JSONArray?): List<ClientAttendanceItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ClientAttendanceItem(
                employee = o.optString("employee", "-"),
                checkIn = o.optString("check_in", "-"),
                checkOut = o.optString("check_out", "-"),
                method = o.optString("method", "-"),
                riskLevel = o.optString("risk_level", "low"),
                riskScore = o.optInt("risk_score", 0),
                forensicSummary = o.optCleanStr("forensic_summary") ?: "",
            )
        }
    }

    private fun parseSiteRollup(arr: JSONArray?): List<ClientSiteRollupItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ClientSiteRollupItem(
                id = o.optInt("id"),
                name = o.optString("name", "-"),
                totalEmployees = o.optInt("total_employees", 0),
                presentToday = o.optInt("present_today", 0),
                lateToday = o.optInt("late_today", 0),
                absentToday = o.optInt("absent_today", 0),
                attendanceRate = o.optInt("attendance_rate", 0),
                isCurrent = o.optBoolean("is_current", false),
            )
        }
    }

    private fun parseRosterToday(arr: JSONArray?): List<ClientRosterTodayItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ClientRosterTodayItem(
                id = o.optInt("id"),
                employeeName = o.optString("employee_name", "-"),
                employeeNip = o.optString("employee_nip", ""),
                shiftName = o.optString("shift_name", "-"),
                startTime = o.optString("start_time", ""),
                endTime = o.optString("end_time", ""),
                workMode = o.optString("work_mode", "-"),
                status = o.optString("status", "-"),
            )
        }
    }

    private fun parseCoverageToday(arr: JSONArray?): List<ClientCoverageTodayItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ClientCoverageTodayItem(
                id = o.optInt("id"),
                absentName = o.optString("absent_name", "-"),
                replacementName = o.optString("replacement_name", "-"),
                shiftName = o.optString("shift_name", "-"),
                reasonCode = o.optString("reason_code", "-"),
                status = o.optString("status", "-"),
            )
        }
    }

    private fun parseLeaves(arr: JSONArray?): List<ClientLeaveItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ClientLeaveItem(
                id = o.optInt("id"),
                employeeName = o.optString("employee_name", "-"),
                employeeNip = o.optString("employee_nip", ""),
                leaveType = o.optString("leave_type", "-"),
                dateFrom = o.optString("date_from", "-"),
                dateTo = o.optString("date_to", "-"),
                reason = o.optString("reason", "-"),
                status = o.optString("status", "-"),
            )
        }
    }

    private fun parseAuditLogs(arr: JSONArray?): List<ClientAuditLogItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ClientAuditLogItem(
                id = o.optInt("id"),
                entityType = o.optString("entity_type", "-"),
                action = o.optString("action", "-"),
                actorEmail = o.optString("actor_email", "-"),
                actorRole = o.optString("actor_role", "-"),
                summary = o.optString("summary", "-"),
                createdAt = o.optString("created_at", "-"),
            )
        }
    }

    private fun parseClientUsers(arr: JSONArray?): List<ClientUserItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ClientUserItem(
                id = o.optInt("id"),
                name = o.optString("name", "-"),
                email = o.optString("email", ""),
                role = o.optString("role", ""),
                isActive = o.optBoolean("is_active", true),
            )
        }
    }

    private fun parseCapabilities(arr: JSONArray?, values: JSONObject): List<ClientCapabilityItem> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val key = o.optString("key")
            val def = o.optBoolean("default_enabled", false)
            ClientCapabilityItem(
                key = key,
                label = o.optString("label", key),
                domain = o.optString("domain", ""),
                enabled = if (values.has(key)) values.optBoolean(key, def) else def,
            )
        }
    }

    private fun JSONObject.optCleanStr(key: String): String? {
        if (isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }

    private fun parseOvertimeHistoryEntries(arr: JSONArray?): List<ClientOvertimeHistoryEntry> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).mapNotNull { idx ->
            val h = arr.optJSONObject(idx) ?: return@mapNotNull null
            ClientOvertimeHistoryEntry(
                action = h.optCleanStr("action") ?: h.optCleanStr("status") ?: "update",
                createdAt = h.optCleanStr("created_at") ?: "-",
            )
        }
    }

    private fun parseOvertimeAuthorization(o: JSONObject): ClientOvertimeItem {
        val actions = o.optJSONObject("allowed_actions")
        val snap = o.optJSONObject("source_snapshot")
        val dutyOpts = o.optJSONObject("duty_options")
        val repArr = dutyOpts?.optJSONArray("replacement_candidates") ?: JSONArray()
        val shiftArr = dutyOpts?.optJSONArray("site_shifts") ?: JSONArray()
        val repList = (0 until repArr.length()).mapNotNull { idx ->
            val r = repArr.optJSONObject(idx) ?: return@mapNotNull null
            val id = r.optInt("employee_id", r.optInt("id", 0))
            if (id <= 0) return@mapNotNull null
            val name = r.optString("name", r.optString("employee_name", "-"))
            val nip = r.optCleanStr("nip")?.let { " ($it)" } ?: ""
            val shift = r.optCleanStr("shift_name")?.let { " · $it" } ?: ""
            val tm = listOfNotNull(r.optCleanStr("start_time"), r.optCleanStr("end_time")).joinToString("–")
            val tmPart = if (tm.isNotBlank()) " $tm" else ""
            ClientOvertimeDutyOption(id = id, label = "$name$nip$shift$tmPart")
        }
        val shiftList = (0 until shiftArr.length()).mapNotNull { idx ->
            val s = shiftArr.optJSONObject(idx) ?: return@mapNotNull null
            val id = s.optInt("id", s.optInt("shift_id", 0))
            if (id <= 0) return@mapNotNull null
            val name = s.optString("name", "Shift")
            val time = listOfNotNull(s.optCleanStr("start_time"), s.optCleanStr("end_time")).joinToString("–")
            ClientOvertimeDutyOption(id = id, label = if (time.isNotBlank()) "$name ($time)" else name)
        }
        return ClientOvertimeItem(
            id = o.optInt("id"),
            kind = "authorization",
            employeeName = o.optString("employee_name", o.optString("employee_email", "-")),
            employeeEmail = o.optString("employee_email", ""),
            employeeNip = o.optCleanStr("employee_nip") ?: "-",
            workDate = o.optString("work_date", "-"),
            authorizationType = o.optString("authorization_type", "hours"),
            approvalTiming = o.optString("approval_timing", "pre_checkout"),
            dutyMode = o.optCleanStr("duty_mode"),
            dutyModeLabel = o.optCleanStr("duty_mode_label"),
            dutyShiftName = o.optCleanStr("duty_shift_name"),
            generatedRosterId = if (o.has("generated_roster_id") && !o.isNull("generated_roster_id")) o.optInt("generated_roster_id").takeIf { it > 0 } else null,
            replacementEmployeeName = o.optCleanStr("replacement_employee_name"),
            incidentReference = o.optCleanStr("incident_reference"),
            requestedMinutes = o.optInt("requested_minutes", 0),
            observedMinutes = o.optInt("observed_minutes", o.optInt("actual_minutes", 0)),
            approvedMinutes = if (o.has("approved_minutes") && !o.isNull("approved_minutes")) o.optInt("approved_minutes") else null,
            liveOvertimeMinutes = o.optInt("live_overtime_minutes", 0),
            liveOverCapMinutes = o.optInt("live_over_cap_minutes", o.optInt("over_cap_minutes", 0)),
            liveStatus = o.optCleanStr("live_status"),
            policyMaxMinutes = if (o.has("policy_max_minutes") && !o.isNull("policy_max_minutes")) o.optInt("policy_max_minutes") else null,
            exceedsPolicyMax = o.optBoolean("exceeds_policy_max", false),
            dutyShortfallToleranceMinutes = if (o.has("duty_shortfall_tolerance_minutes") && !o.isNull("duty_shortfall_tolerance_minutes")) o.optInt("duty_shortfall_tolerance_minutes") else 90,
            dutyMaximumMinutes = if (o.has("duty_maximum_minutes") && !o.isNull("duty_maximum_minutes")) o.optInt("duty_maximum_minutes") else 720,
            policyVersion = o.optCleanStr("policy_version"),
            slaHours = o.optInt("sla_hours", 48),
            isOverdue = o.optBoolean("is_overdue", false),
            isOvernight = o.optBoolean("is_overnight", false),
            overtimePeriodStatus = o.optCleanStr("overtime_period_status"),
            approvalRoutingActive = actions?.optBoolean("approval_routing_active", false) ?: false,
            status = o.optString("status", "submitted"),
            reason = o.optCleanStr("reason"),
            rejectionReason = o.optCleanStr("rejection_reason") ?: o.optCleanStr("decision_note"),
            checkinTime = snap?.optCleanStr("checkin_at") ?: snap?.optCleanStr("checkin_time") ?: o.optCleanStr("checkin_at"),
            checkoutTime = o.optCleanStr("checkout_at") ?: snap?.optCleanStr("checkout_at") ?: snap?.optCleanStr("checkout_time"),
            scheduleStart = o.optCleanStr("scheduled_start") ?: snap?.optCleanStr("schedule_start"),
            scheduleEnd = o.optCleanStr("scheduled_end") ?: snap?.optCleanStr("schedule_end"),
            instructedByName = o.optCleanStr("instructed_by_name"),
            instructedByRole = o.optCleanStr("instructed_by_role"),
            instructionChannel = o.optCleanStr("instruction_channel"),
            canApprove = actions?.optBoolean("approve", false) ?: false,
            canReject = actions?.optBoolean("reject", false) ?: false,
            history = parseOvertimeHistoryEntries(o.optJSONArray("history")),
            dutyReplacementOptions = repList,
            dutyShiftOptions = shiftList,
        )
    }

    private fun parseOvertimeRequest(o: JSONObject): ClientOvertimeItem {
        val actions = o.optJSONObject("allowed_actions")
        val calc = o.optJSONObject("calculation")
        return ClientOvertimeItem(
            id = o.optInt("id"),
            kind = "request",
            employeeName = o.optString("employee_name", o.optString("employee_email", "-")),
            employeeEmail = o.optString("employee_email", ""),
            employeeNip = o.optCleanStr("employee_nip") ?: "-",
            workDate = o.optString("work_date", "-"),
            authorizationType = o.optCleanStr("overtime_type") ?: o.optCleanStr("request_type") ?: "hours",
            approvalTiming = "post_checkout",
            dutyMode = o.optCleanStr("duty_mode"),
            dutyModeLabel = o.optCleanStr("overtime_category_label") ?: o.optCleanStr("overtime_type_label"),
            requestedMinutes = o.optInt("requested_minutes", 0),
            observedMinutes = o.optInt("actual_minutes", o.optInt("requested_minutes", 0)),
            approvedMinutes = if (o.has("approved_minutes") && !o.isNull("approved_minutes")) o.optInt("approved_minutes") else null,
            timesheetId = if (o.has("timesheet_id") && !o.isNull("timesheet_id")) o.optInt("timesheet_id").takeIf { it > 0 } else null,
            eligibleMinutes = if (calc != null && calc.has("eligible_minutes") && !calc.isNull("eligible_minutes")) calc.optInt("eligible_minutes") else null,
            overtimePeriodStatus = o.optCleanStr("overtime_period_status"),
            approvalRoutingActive = actions?.optBoolean("approval_routing_active", false) ?: false,
            status = o.optString("status", "submitted"),
            reason = o.optCleanStr("reason"),
            rejectionReason = o.optCleanStr("rejection_reason") ?: o.optCleanStr("decision_note"),
            checkinTime = null,
            checkoutTime = null,
            scheduleStart = null,
            scheduleEnd = null,
            instructedByName = null,
            instructedByRole = null,
            instructionChannel = null,
            canApprove = actions?.optBoolean("approve", false) ?: false,
            canReject = actions?.optBoolean("reject", false) ?: false,
            history = parseOvertimeHistoryEntries(o.optJSONArray("history")),
        )
    }
}
