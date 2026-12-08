package id.my.feira.app.hris.mobile.client

import id.my.feira.app.hris.mobile.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ClientDashboardApi {
    private val baseUrl = BuildConfig.HRIS_BASE_URL.trimEnd('/') + "/api/v1/mobile"

    suspend fun fetchDashboard(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int? = null,
    ): Result<ClientDashboardState> = withContext(Dispatchers.IO) {
        runCatching {
            val query = if (siteId != null && siteId > 0) "?site_id=$siteId" else ""
            val root = requestJson("GET", "/client/dashboard$query", accessToken, deviceSessionId, null)
            val data = root.optJSONObject("data") ?: JSONObject()
            parseDashboardState(data)
        }
    }

    suspend fun fetchAttendanceRange(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        fromDate: String,
        toDate: String,
    ): Result<List<ClientAttendanceRangeItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val f = URLEncoder.encode(fromDate, "UTF-8")
            val t = URLEncoder.encode(toDate, "UTF-8")
            val root = requestJson(
                "GET",
                "/client/attendance/range?site_id=$siteId&from=$f&to=$t",
                accessToken,
                deviceSessionId,
                null,
            )
            val arr = root.optJSONObject("data")?.optJSONArray("items") ?: JSONArray()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                ClientAttendanceRangeItem(
                    employee = o.optString("employee", o.optString("name", "-")),
                    date = o.optString("date", o.optString("work_date", "-")),
                    time = o.optString("time", o.optString("check_time", "-")),
                    action = o.optString("action", o.optString("event_type", "-")),
                    method = o.optString("method", "-"),
                    riskLevel = o.optString("risk_level", "low"),
                )
            }
        }
    }

    suspend fun updateSite(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        name: String,
        timezone: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        notes: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply {
                put("site_id", siteId)
                put("name", name)
                put("timezone", timezone)
                put("latitude", latitude)
                put("longitude", longitude)
                put("radius_meters", radiusMeters)
                put("notes", notes)
            }
            val root = requestJson("POST", "/client/site/update", accessToken, deviceSessionId, body)
            root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "Site berhasil diperbarui." }
        }
    }

    suspend fun createEmployee(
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
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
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
                put("status", "ACTIVE")
            }
            val root = requestJson("POST", "/client/employees/create", accessToken, deviceSessionId, body)
            root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "Pegawai berhasil ditambahkan." }
        }
    }

    suspend fun createClientUser(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        name: String,
        email: String,
        role: String,
        password: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply {
                put("site_id", siteId)
                put("name", name)
                put("email", email)
                put("role", role)
                put("password", password)
            }
            val root = requestJson("POST", "/client/users/create", accessToken, deviceSessionId, body)
            root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "User client berhasil ditambahkan." }
        }
    }

    suspend fun toggleClientUser(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        userId: Int,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply { put("site_id", siteId) }
            val root = requestJson("POST", "/client/users/$userId/toggle", accessToken, deviceSessionId, body)
            root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "Status user diperbarui." }
        }
    }

    suspend fun changePassword(
        accessToken: String,
        deviceSessionId: String,
        currentPassword: String,
        newPassword: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject().apply {
                put("current_password", currentPassword)
                put("new_password", newPassword)
            }
            val root = requestJson("POST", "/client/password/change", accessToken, deviceSessionId, body)
            root.optJSONObject("data")?.optString("message").orEmpty().ifBlank { "Password berhasil diperbarui." }
        }
    }

    suspend fun saveCapabilities(
        accessToken: String,
        deviceSessionId: String,
        siteId: Int,
        effectiveFrom: String,
        capabilities: Map<String, Boolean>,
        expectedRevision: Int?,
    ): Result<Pair<String, Int?>> = withContext(Dispatchers.IO) {
        runCatching {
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
            val root = requestJson("POST", "/client/capabilities", accessToken, deviceSessionId, body)
            val data = root.optJSONObject("data") ?: JSONObject()
            val msg = data.optString("message").ifBlank { "Employee Capability site berhasil diperbarui." }
            val rev = if (data.has("revision") && !data.isNull("revision")) data.optInt("revision") else null
            msg to rev
        }
    }

    private fun requestJson(
        method: String,
        path: String,
        accessToken: String,
        deviceSessionId: String,
        body: JSONObject?,
    ): JSONObject {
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
        if (code !in 200..299 || !json.optBoolean("ok", code in 200..299)) {
            val errMsg = json.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: json.optString("message").takeIf { it.isNotBlank() }
                ?: "Permintaan gagal ($code)."
            error(errMsg)
        }
        return json
    }

    private fun parseDashboardState(data: JSONObject): ClientDashboardState {
        val clientObj = data.optJSONObject("client") ?: JSONObject()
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
                reportKehadiran = true,
                patrolOps = policyObj.optBoolean("patrol_ops", false),
                guardTour = policyObj.optBoolean("guard_tour", false),
                payroll = policyObj.optBoolean("payroll", false),
            ),
            canManageSite = data.optBoolean("can_manage_site", false),
            canManagePolicies = data.optBoolean("can_manage_policies", false),
            canAddEmployees = data.optBoolean("can_add_employees", false),
            kpis = ClientKpis(
                totalEmployees = kpiObj.optInt("total_employees"),
                presentToday = kpiObj.optInt("present_today"),
                lateToday = kpiObj.optInt("late_today"),
                absentToday = kpiObj.optInt("absent_today"),
                leaveSakit = kpiObj.optInt("leave_sakit"),
                leaveIzin = kpiObj.optInt("leave_izin"),
                leavePending = kpiObj.optInt("leave_pending"),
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
                    slaSummary = it.optString("sla_summary", ""),
                )
            },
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
}
