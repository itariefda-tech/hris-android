package id.my.feira.app.hris.mobile.auth

import android.os.Build
import id.my.feira.app.hris.mobile.BuildConfig
import id.my.feira.app.hris.mobile.attendance.AttendanceAnnouncementItem
import id.my.feira.app.hris.mobile.attendance.AttendanceBreakStatus
import id.my.feira.app.hris.mobile.attendance.AttendanceDailyRecord
import id.my.feira.app.hris.mobile.attendance.AttendanceLeaveItem
import id.my.feira.app.hris.mobile.attendance.AttendanceMonthlySummary
import id.my.feira.app.hris.mobile.attendance.AttendanceNotificationItem
import id.my.feira.app.hris.mobile.attendance.AttendanceOvertimePolicy
import id.my.feira.app.hris.mobile.attendance.AttendancePolicy
import id.my.feira.app.hris.mobile.attendance.AttendanceReceipt
import id.my.feira.app.hris.mobile.attendance.AttendanceRegularizationItem
import id.my.feira.app.hris.mobile.attendance.AttendanceScheduleItem
import id.my.feira.app.hris.mobile.attendance.AttendanceShift
import id.my.feira.app.hris.mobile.attendance.AttendanceSite
import id.my.feira.app.hris.mobile.attendance.AttendanceSubmitRequest
import id.my.feira.app.hris.mobile.attendance.AttendanceTodayContext
import id.my.feira.app.hris.mobile.attendance.DutyStatus
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import java.nio.charset.StandardCharsets
import javax.net.ssl.SSLException
import java.time.LocalDate
import java.util.UUID

interface MobileApi {
    fun employeeRequest(method: String, path: String, body: JSONObject?, accessToken: String, sessionId: String): MobileResult<JSONObject> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Fitur belum tersedia.", false))
    fun login(email: String, password: String, installationId: String): MobileResult<MobileTokenPair>
    fun refresh(credential: MobileTokenPair): MobileResult<MobileTokenPair>
    fun logout(credential: MobileTokenPair): MobileResult<Unit>
    fun bootstrap(accessToken: String, deviceSessionId: String): MobileResult<BootstrapSnapshot>
    fun getProfilePhoto(accessToken: String, deviceSessionId: String): MobileResult<ByteArray?> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Foto profil belum tersedia.", false))
    fun updateProfilePhoto(
        accessToken: String,
        deviceSessionId: String,
        photoBytes: ByteArray,
    ): MobileResult<ByteArray?> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Update foto profil belum tersedia.", false))
    fun getAttendanceToday(accessToken: String, deviceSessionId: String): MobileResult<AttendanceTodayContext> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Not implemented", false))
    fun getLogisticsReport(accessToken: String, deviceSessionId: String): MobileResult<id.my.feira.app.hris.mobile.attendance.LogisticsReport?> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Catatan logistik belum tersedia.", false))
    fun getSchedule(
        accessToken: String,
        deviceSessionId: String,
        fromDate: String? = null,
        toDate: String? = null,
    ): MobileResult<List<AttendanceScheduleItem>> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Jadwal belum tersedia.", false))
    fun getLeaveRequests(
        accessToken: String,
        deviceSessionId: String,
        cursor: Long = 0,
    ): MobileResult<List<AttendanceLeaveItem>> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Riwayat izin belum tersedia.", false))
    fun getRegularizations(
        accessToken: String,
        deviceSessionId: String,
        cursor: Long = 0,
    ): MobileResult<List<AttendanceRegularizationItem>> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Riwayat koreksi belum tersedia.", false))
    fun getAttendanceSummary(
        accessToken: String,
        deviceSessionId: String,
        month: String? = null,
    ): MobileResult<AttendanceMonthlySummary> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Ringkasan presensi belum tersedia.", false))
    fun getDailyAttendance(
        accessToken: String,
        deviceSessionId: String,
        date: String,
    ): MobileResult<AttendanceDailyRecord> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Data presensi harian belum tersedia.", false))
    fun getNotifications(
        accessToken: String,
        deviceSessionId: String,
        cursor: Long = 0,
    ): MobileResult<List<AttendanceNotificationItem>> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Pemberitahuan belum tersedia.", false))
    fun ackNotification(
        accessToken: String,
        deviceSessionId: String,
        notificationId: Long,
    ): MobileResult<Unit> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Tandai dibaca belum tersedia.", false))
    fun ackAllNotifications(
        accessToken: String,
        deviceSessionId: String,
    ): MobileResult<Unit> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Tandai semua dibaca belum tersedia.", false))
    fun getAnnouncements(
        accessToken: String,
        deviceSessionId: String,
    ): MobileResult<List<AttendanceAnnouncementItem>> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Pengumuman belum tersedia.", false))
    fun getPersonalArchive(
        accessToken: String,
        deviceSessionId: String
    ): MobileResult<id.my.feira.app.hris.mobile.attendance.PersonalArchivePayload> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Data archive belum tersedia.", false))
    fun uploadDocument(
        accessToken: String,
        deviceSessionId: String,
        documentType: String,
        documentName: String,
        documentNumber: String = "",
        notes: String = "",
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String = "application/pdf",
    ): MobileResult<Unit> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Upload dokumen belum tersedia.", false))
    fun getPayslips(
        accessToken: String,
        deviceSessionId: String,
        cursor: String? = null
    ): MobileResult<id.my.feira.app.hris.mobile.attendance.PayslipListPayload> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Data slip gaji belum tersedia.", false))
    fun ackAnnouncement(
        accessToken: String,
        deviceSessionId: String,
        announcementId: Long,
    ): MobileResult<Unit> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Tandai pengumuman dibaca belum tersedia.", false))
    fun attendanceCheckin(accessToken: String, deviceSessionId: String, request: AttendanceSubmitRequest): MobileResult<AttendanceReceipt> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Not implemented", false))
    fun attendanceCheckout(accessToken: String, deviceSessionId: String, request: AttendanceSubmitRequest): MobileResult<AttendanceReceipt> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Not implemented", false))
    fun submitOnboardingPhoto(
        email: String,
        tempPassword: String,
        photoBytes: ByteArray,
    ): MobileResult<Unit> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Fitur belum tersedia.", false))
    fun submitOnboardingPassword(
        email: String,
        currentPassword: String,
        newPassword: String,
        newPassword2: String,
        installationId: String,
    ): MobileResult<MobileTokenPair> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Fitur belum tersedia.", false))
    fun signup(
        request: SignupRequest,
        installationId: String,
    ): MobileResult<MobileTokenPair> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Fitur belum tersedia.", false))
    fun forgotPassword(
        identifier: String,
        loginType: String = "email",
        method: String = "email_link",
    ): MobileResult<String> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Fitur belum tersedia.", false))
    fun resetPassword(
        token: String,
        newPassword: String,
        newPassword2: String,
    ): MobileResult<String> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Fitur belum tersedia.", false))
}

class HttpMobileApi(private val configuredBaseUrl: String) : MobileApi {
    private val baseUrl = configuredBaseUrl.trim().removeSuffix("/")
    override fun employeeRequest(method: String, path: String, body: JSONObject?, accessToken: String, sessionId: String): MobileResult<JSONObject> =
        request(method, path, body, accessToken, sessionId)

    override fun getSchedule(
        accessToken: String,
        deviceSessionId: String,
        fromDate: String?,
        toDate: String?,
    ): MobileResult<List<AttendanceScheduleItem>> {
        val today = LocalDate.now()
        val start = fromDate ?: today.minusDays(3).toString()
        val end = toDate ?: today.plusDays(6).toString()
        return employeeRequest("GET", "/schedule?from=$start&to=$end", null, accessToken, deviceSessionId).map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            val list = mutableListOf<AttendanceScheduleItem>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                list.add(
                    AttendanceScheduleItem(
                        date = item.optString("date"),
                        shiftName = item.optString("shift_name").takeIf { it.isNotBlank() },
                        startTime = item.optString("start_time").takeIf { it.isNotBlank() },
                        endTime = item.optString("end_time").takeIf { it.isNotBlank() },
                        siteName = item.optString("site_name").takeIf { it.isNotBlank() },
                        isReady = item.optBoolean("ready", false),
                        isOffDay = item.optBoolean("off_day", false),
                        workMode = item.optString("work_mode").takeIf { it.isNotBlank() },
                    )
                )
            }
            list
        }
    }

    override fun getLeaveRequests(
        accessToken: String,
        deviceSessionId: String,
        cursor: Long,
    ): MobileResult<List<AttendanceLeaveItem>> {
        val path = if (cursor > 0) "/leave/requests?cursor=$cursor" else "/leave/requests"
        return employeeRequest("GET", path, null, accessToken, deviceSessionId).map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            val list = mutableListOf<AttendanceLeaveItem>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                list.add(
                    AttendanceLeaveItem(
                        id = item.optLong("id"),
                        leaveType = item.optString("leave_type"),
                        requestKind = item.optString("request_kind").takeIf { it.isNotBlank() },
                        dateFrom = item.optString("date_from"),
                        dateTo = item.optString("date_to"),
                        reason = item.optString("reason").takeIf { it.isNotBlank() },
                        status = item.optString("status", "PENDING"),
                        createdAt = item.optString("created_at").takeIf { it.isNotBlank() },
                    )
                )
            }
            list
        }
    }

    override fun getRegularizations(
        accessToken: String,
        deviceSessionId: String,
        cursor: Long,
    ): MobileResult<List<AttendanceRegularizationItem>> {
        val path = if (cursor > 0) "/regularizations?cursor=$cursor" else "/regularizations"
        return employeeRequest("GET", path, null, accessToken, deviceSessionId).map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            val list = mutableListOf<AttendanceRegularizationItem>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                list.add(
                    AttendanceRegularizationItem(
                        id = item.optLong("id"),
                        workDate = item.optString("work_date"),
                        correctionType = item.optString("correction_type"),
                        regularizationType = item.optString("regularization_type").takeIf { it.isNotBlank() && it != "null" },
                        time = item.optString("time").takeIf { it.isNotBlank() && it != "null" },
                        reason = item.optString("reason").takeIf { it.isNotBlank() },
                        status = item.optString("status", "PENDING"),
                        createdAt = item.optString("created_at").takeIf { it.isNotBlank() },
                    )
                )
            }
            list
        }
    }

    override fun getAttendanceSummary(
        accessToken: String,
        deviceSessionId: String,
        month: String?,
    ): MobileResult<AttendanceMonthlySummary> {
        val path = if (!month.isNullOrBlank()) "/attendance/summary?month=$month" else "/attendance/summary"
        return employeeRequest("GET", path, null, accessToken, deviceSessionId).map { data ->
            val daysArray = data.optJSONArray("days")
            val daysList = mutableListOf<id.my.feira.app.hris.mobile.attendance.AttendanceDayItem>()
            if (daysArray != null) {
                for (i in 0 until daysArray.length()) {
                    val d = daysArray.optJSONObject(i) ?: continue
                    daysList.add(
                        id.my.feira.app.hris.mobile.attendance.AttendanceDayItem(
                            date = d.optString("date"),
                            dayName = d.optString("day_name"),
                            status = d.optString("status"),
                            statusLabel = d.optString("status_label", d.optString("status")),
                            checkin = d.optString("checkin").takeIf { it.isNotBlank() },
                            checkout = d.optString("checkout").takeIf { it.isNotBlank() },
                        )
                    )
                }
            }
            AttendanceMonthlySummary(
                present = data.optInt("present", 0),
                late = data.optInt("late", 0),
                izin = data.optInt("izin", 0),
                sakit = data.optInt("sakit", 0),
                leave = data.optInt("leave", 0),
                absent = data.optInt("absent", 0),
                workingDays = data.optInt("working_days", 0),
                period = data.optString("period").takeIf { it.isNotBlank() },
                days = daysList,
            )
        }
    }

    override fun getDailyAttendance(
        accessToken: String,
        deviceSessionId: String,
        date: String,
    ): MobileResult<AttendanceDailyRecord> {
        return employeeRequest("GET", "/attendance/daily?date=$date", null, accessToken, deviceSessionId).map { data ->
            val leaveObj = data.optJSONObject("leave")
            AttendanceDailyRecord(
                date = data.optString("date", date),
                status = data.optString("status", "NOT_RECORDED"),
                checkinTime = data.optString("checkin_time").takeIf { it.isNotBlank() },
                checkoutTime = data.optString("checkout_time").takeIf { it.isNotBlank() },
                shiftName = data.optString("shift_name").takeIf { it.isNotBlank() },
                shiftStart = data.optString("shift_start").takeIf { it.isNotBlank() },
                shiftEnd = data.optString("shift_end").takeIf { it.isNotBlank() },
                siteName = data.optString("site_name").takeIf { it.isNotBlank() },
                isOffDay = data.optBoolean("is_off_day", false),
                leaveType = leaveObj?.optString("type"),
                leaveReason = leaveObj?.optString("reason"),
                method = data.optString("method").takeIf { it.isNotBlank() },
            )
        }
    }

    override fun getNotifications(
        accessToken: String,
        deviceSessionId: String,
        cursor: Long,
    ): MobileResult<List<AttendanceNotificationItem>> {
        val query = if (cursor > 0) "?cursor=$cursor" else ""
        return employeeRequest("GET", "/notifications$query", null, accessToken, deviceSessionId).map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            val list = mutableListOf<AttendanceNotificationItem>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                list.add(
                    AttendanceNotificationItem(
                        id = item.optLong("id"),
                        title = item.optString("title", "Pemberitahuan HRIS"),
                        message = item.optString("message", ""),
                        type = item.optString("type", "info"),
                        isRead = item.optBoolean("is_read", false),
                        createdAt = item.optString("created_at", ""),
                    )
                )
            }
            list
        }
    }

    override fun ackNotification(
        accessToken: String,
        deviceSessionId: String,
        notificationId: Long,
    ): MobileResult<Unit> =
        employeeRequest("POST", "/notifications/$notificationId/ack", JSONObject(), accessToken, deviceSessionId).map { }

    override fun ackAllNotifications(
        accessToken: String,
        deviceSessionId: String,
    ): MobileResult<Unit> =
        employeeRequest("POST", "/notifications/ack-all", JSONObject(), accessToken, deviceSessionId).map { }

    override fun getAnnouncements(
        accessToken: String,
        deviceSessionId: String,
    ): MobileResult<List<AttendanceAnnouncementItem>> =
        employeeRequest("GET", "/announcements", null, accessToken, deviceSessionId).map { data ->
            val arr = data.optJSONArray("items") ?: JSONArray()
            val list = mutableListOf<AttendanceAnnouncementItem>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                list.add(
                    AttendanceAnnouncementItem(
                        id = item.optLong("id"),
                        title = item.optString("title", "Pengumuman"),
                        message = item.optString("message", ""),
                        targetType = item.optString("target_type", "global"),
                        isMandatory = item.optBoolean("is_mandatory", false),
                        isRead = item.optBoolean("is_read", false),
                        createdAt = item.optString("created_at", ""),
                        readAt = item.optString("read_at").takeIf { it.isNotBlank() && it != "null" },
                    )
                )
            }
            list
        }

    override fun ackAnnouncement(
        accessToken: String,
        deviceSessionId: String,
        announcementId: Long,
    ): MobileResult<Unit> =
        employeeRequest("POST", "/announcements/$announcementId/ack", JSONObject(), accessToken, deviceSessionId).map { }

    override fun getProfilePhoto(accessToken: String, deviceSessionId: String): MobileResult<ByteArray?> =
        request("GET", "/me/profile-photo", null, accessToken, deviceSessionId).flatMap(ProfilePhotoCodec::decode)

    override fun updateProfilePhoto(
        accessToken: String,
        deviceSessionId: String,
        photoBytes: ByteArray,
    ): MobileResult<ByteArray?> {
        val fields = mapOf("capture_source" to "camera")
        val res = requestMultipartWithEnvelope(
            path = "/me/profile-photo",
            fields = fields,
            fileFieldName = "photo",
            fileName = "profile.jpg",
            fileBytes = photoBytes,
            mimeType = "image/jpeg",
            accessToken = accessToken,
            sessionId = deviceSessionId,
        )
        return when (res) {
            is EnvelopeResponse.Success -> ProfilePhotoCodec.decode(res.data)
            is EnvelopeResponse.Error -> MobileResult.Failure(
                MobileApiError(
                    code = res.envelope.optString("code", "REQUEST_FAILED"),
                    message = res.envelope.optString("message", "Gagal memperbarui foto profil."),
                    retryable = res.envelope.optBoolean("retryable", res.status == 429 || res.status >= 500),
                    extra = res.envelope,
                )
            )
            is EnvelopeResponse.Failure -> MobileResult.Failure(res.error)
        }
    }

    override fun getPersonalArchive(
        accessToken: String,
        deviceSessionId: String
    ): MobileResult<id.my.feira.app.hris.mobile.attendance.PersonalArchivePayload> {
        return employeeRequest("GET", "/me/profile-dossier", null, accessToken, deviceSessionId).map { data ->
            val profile = data.optJSONObject("profile") ?: org.json.JSONObject()
            val employee = data.optJSONObject("employee") ?: org.json.JSONObject()
            val assignment = data.optJSONObject("assignment") ?: org.json.JSONObject()
            val archiveObj = data.optJSONObject("archive") ?: org.json.JSONObject()
            val itemsArr = archiveObj.optJSONArray("items") ?: org.json.JSONArray()
            val items = (0 until itemsArr.length()).mapNotNull { i ->
                val obj = itemsArr.optJSONObject(i) ?: return@mapNotNull null
                id.my.feira.app.hris.mobile.attendance.PersonalArchiveItem(
                    key = obj.optString("key"),
                    label = obj.optString("label"),
                    status = obj.optString("status")
                )
            }
            val emergName = employee.optString("emergency_contact_name", "").trim()
            val emergPhone = employee.optString("emergency_contact_phone", "").trim()
            val emergRel = employee.optString("emergency_contact_relation", "").trim()
            val emergParts = listOfNotNull(
                emergName.takeIf { it.isNotBlank() && it != "-" },
                emergRel.takeIf { it.isNotBlank() && it != "-" }?.let { "($it)" },
                emergPhone.takeIf { it.isNotBlank() && it != "-" }
            )
            val formattedEmergency = if (emergParts.isNotEmpty()) emergParts.joinToString(" ") else "-"

            id.my.feira.app.hris.mobile.attendance.PersonalArchivePayload(
                name = profile.optString("name", "-"),
                email = profile.optString("email", "-"),
                site = profile.optString("site", "-"),
                client = profile.optString("client", "-"),
                jobTitle = profile.optString("job_title", "-"),
                post = assignment.optString("post", "-"),
                dutyStatus = profile.optString("duty_status", "-"),
                shift = assignment.optString("shift", "-"),
                nik = employee.optString("nik", "-"),
                phone = employee.optString("no_hp", "-"),
                address = employee.optString("address", "-"),
                gender = employee.optString("gender", "-"),
                maritalStatus = employee.optString("status_nikah", "-"),
                notes = employee.optString("notes", "-"),
                archiveVerified = archiveObj.optInt("verified", 0),
                archivePending = archiveObj.optInt("pending", 0),
                archiveTotal = items.size,
                items = items,
                employeeNumber = employee.optString("employee_number", "-"),
                birthPlace = employee.optString("place_of_birth", "-"),
                birthDate = employee.optString("date_of_birth", "-"),
                religion = employee.optString("religion", "-"),
                bloodType = employee.optString("blood_type", "-"),
                nationality = employee.optString("nationality", "-"),
                ktpNumber = employee.optString("ktp_number", "-"),
                npwpNumber = employee.optString("npwp_number", "-"),
                firstJoinDate = employee.optString("first_join_date", "-"),
                province = employee.optString("province", "-"),
                city = employee.optString("city", "-"),
                district = employee.optString("district", "-"),
                village = employee.optString("village", "-"),
                postalCode = employee.optString("postal_code", "-"),
                numberOfDependents = employee.optString("number_of_dependents", "-"),
                emergencyContact = formattedEmergency,
            )
        }
    }

    override fun uploadDocument(
        accessToken: String,
        deviceSessionId: String,
        documentType: String,
        documentName: String,
        documentNumber: String,
        notes: String,
        fileBytes: ByteArray,
        fileName: String,
        mimeType: String,
    ): MobileResult<Unit> {
        val fields = mutableMapOf(
            "document_type" to documentType.trim(),
            "document_name" to documentName.trim(),
        )
        if (documentNumber.isNotBlank()) fields["document_number"] = documentNumber.trim()
        if (notes.isNotBlank()) fields["notes"] = notes.trim()

        return when (val res = requestMultipartWithEnvelope(
            path = "/documents/upload",
            fields = fields,
            fileFieldName = "file",
            fileName = fileName,
            fileBytes = fileBytes,
            mimeType = mimeType,
            accessToken = accessToken,
            sessionId = deviceSessionId,
        )) {
            is EnvelopeResponse.Success -> MobileResult.Success(Unit)
            is EnvelopeResponse.Error -> MobileResult.Failure(
                MobileApiError(
                    code = res.envelope.optString("code", "UPLOAD_FAILED"),
                    message = res.envelope.optString("message", "Gagal mengunggah dokumen."),
                    retryable = res.envelope.optBoolean("retryable", res.status == 429 || res.status >= 500),
                    extra = res.envelope,
                )
            )
            is EnvelopeResponse.Failure -> MobileResult.Failure(res.error)
        }
    }

    override fun getPayslips(
        accessToken: String,
        deviceSessionId: String,
        cursor: String?
    ): MobileResult<id.my.feira.app.hris.mobile.attendance.PayslipListPayload> {
        val path = if (cursor != null) "/payroll/payslips?cursor=$cursor" else "/payroll/payslips"
        return employeeRequest("GET", path, null, accessToken, deviceSessionId).map { data ->
            val arr = data.optJSONArray("items") ?: org.json.JSONArray()
            val items = (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val amountsObj = obj.optJSONObject("amounts") ?: org.json.JSONObject()
                val attObj = obj.optJSONObject("attendance") ?: org.json.JSONObject()
                val compObj = obj.optJSONObject("components") ?: org.json.JSONObject()
                val allowObj = compObj.optJSONObject("allowances") ?: org.json.JSONObject()
                val dedObj = compObj.optJSONObject("deductions") ?: org.json.JSONObject()
                val allowMap = mutableMapOf<String, Double>()
                allowObj.keys().forEach { k -> allowMap[k] = allowObj.optDouble(k, 0.0) }
                val dedMap = mutableMapOf<String, Double>()
                dedObj.keys().forEach { k -> dedMap[k] = dedObj.optDouble(k, 0.0) }
                id.my.feira.app.hris.mobile.attendance.PayslipItem(
                    reference = obj.optString("reference", ""),
                    period = obj.optString("period", ""),
                    status = obj.optString("status", ""),
                    publishedAt = obj.optString("published_at").takeIf { it.isNotBlank() },
                    payDate = obj.optString("pay_date").takeIf { it.isNotBlank() },
                    currency = obj.optString("currency", "IDR"),
                    amounts = id.my.feira.app.hris.mobile.attendance.PayslipAmounts(
                        baseSalary = amountsObj.optDouble("base_salary", 0.0),
                        grossSalary = amountsObj.optDouble("gross_salary", 0.0),
                        allowances = amountsObj.optDouble("allowances", 0.0),
                        deductions = amountsObj.optDouble("deductions", 0.0),
                        netSalary = amountsObj.optDouble("net_salary", 0.0)
                    ),
                    attendance = id.my.feira.app.hris.mobile.attendance.PayslipAttendance(
                        workingDays = attObj.optInt("working_days", 0),
                        attendanceDays = attObj.optInt("attendance_days", 0),
                        leaveDays = attObj.optInt("leave_days", 0),
                        lateDays = attObj.optInt("late_days", 0),
                        absentDays = attObj.optInt("absent_days", 0)
                    ),
                    allowanceComponents = allowMap,
                    deductionComponents = dedMap
                )
            }
            id.my.feira.app.hris.mobile.attendance.PayslipListPayload(
                items = items,
                nextCursor = data.optString("next_cursor").takeIf { it.isNotBlank() },
                privacy = data.optString("privacy").takeIf { it.isNotBlank() }
            )
        }
    }

    override fun login(email: String, password: String, installationId: String): MobileResult<MobileTokenPair> {
        fun makePayload(replaceSessionKey: String? = null) = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
            put("login_attempt_id", UUID.randomUUID().toString())
            if (!replaceSessionKey.isNullOrBlank()) {
                put("replace_session_id", replaceSessionKey)
            }
            put("device", JSONObject().apply {
                put("installation_id", installationId)
                put("label", "${Build.MANUFACTURER} ${Build.MODEL}".take(120))
                put("os_version", Build.VERSION.RELEASE.take(40))
            })
        }

        val firstAttempt = requestWithEnvelope("POST", "/auth/login", makePayload(), null, null)
        val finalResponse = when (firstAttempt) {
            is EnvelopeResponse.Success -> firstAttempt
            is EnvelopeResponse.Error -> {
                val activeSessions = firstAttempt.envelope.optJSONArray("active_sessions")
                if (firstAttempt.status == 409 && activeSessions != null && activeSessions.length() > 0) {
                    // Jika batas sesi tercapai, ambil sesi terlama (elemen terakhir karena urutan DESC) untuk digantikan
                    val oldest = activeSessions.optJSONObject(activeSessions.length() - 1)
                        ?: activeSessions.optJSONObject(0)
                    val replaceKey = oldest?.optString("session_key")
                    if (!replaceKey.isNullOrBlank()) {
                        requestWithEnvelope("POST", "/auth/login", makePayload(replaceKey), null, null)
                    } else {
                        firstAttempt
                    }
                } else {
                    firstAttempt
                }
            }
            is EnvelopeResponse.Failure -> firstAttempt
        }

        return when (finalResponse) {
            is EnvelopeResponse.Success -> tokenPair(finalResponse.data)
            is EnvelopeResponse.Error -> MobileResult.Failure(
                MobileApiError(
                    code = finalResponse.envelope.optString("code", "REQUEST_FAILED"),
                    message = finalResponse.envelope.optString("message", "Permintaan tidak dapat diproses."),
                    retryable = finalResponse.envelope.optBoolean("retryable", finalResponse.status == 429 || finalResponse.status >= 500),
                    extra = finalResponse.envelope,
                ),
            )
            is EnvelopeResponse.Failure -> MobileResult.Failure(finalResponse.error)
        }
    }

    override fun refresh(credential: MobileTokenPair): MobileResult<MobileTokenPair> =
        request(
            "POST",
            "/auth/refresh",
            JSONObject().put("refresh_token", credential.refreshToken),
            null,
            credential.deviceSessionId,
        ).flatMap(::tokenPair)

    override fun logout(credential: MobileTokenPair): MobileResult<Unit> =
        request(
            "POST",
            "/auth/logout",
            JSONObject().put("refresh_token", credential.refreshToken),
            null,
            credential.deviceSessionId,
        ).map { Unit }

    override fun bootstrap(accessToken: String, deviceSessionId: String): MobileResult<BootstrapSnapshot> =
        request("GET", "/bootstrap", null, accessToken, deviceSessionId).flatMap { data ->
            BootstrapSnapshotParser.fromJson(data.toString())?.let { MobileResult.Success(it) }
                ?: MobileResult.Failure(MobileApiError("INVALID_BOOTSTRAP", "Respons bootstrap tidak valid.", false))
        }

    override fun getAttendanceToday(accessToken: String, deviceSessionId: String): MobileResult<AttendanceTodayContext> =
        request("GET", "/attendance/today", null, accessToken, deviceSessionId).flatMap { data ->
            val dutyStr = data.optString("duty_status", "OFF_DUTY")
            val duty = when (dutyStr.uppercase()) {
                "ON_DUTY" -> DutyStatus.ON_DUTY
                "SHIFT_CLOSED" -> DutyStatus.SHIFT_CLOSED
                else -> DutyStatus.OFF_DUTY
            }
            val siteObj = data.optJSONObject("site")
            val site = siteObj?.let {
                AttendanceSite(
                    id = it.optLong("id").takeIf { id -> id > 0 },
                    name = it.optString("name", "Site"),
                    lat = it.optDouble("lat").takeIf { !it.isNaN() },
                    lng = it.optDouble("lng").takeIf { !it.isNaN() },
                    radiusMeters = it.optDouble("radius_meters", 100.0),
                )
            }
            val shiftObj = data.optJSONObject("shift")
            val shift = shiftObj?.let {
                AttendanceShift(
                    name = it.optString("name", "Shift"),
                    startTime = it.optString("start_time").takeIf { s -> s.isNotBlank() },
                    endTime = it.optString("end_time").takeIf { s -> s.isNotBlank() },
                )
            }
            val policyObj = data.optJSONObject("policy")
            val policy = AttendancePolicy(
                allowGps = policyObj?.optBoolean("allow_gps", true) ?: true,
                allowQr = policyObj?.optBoolean("allow_qr", false) ?: false,
                requireSelfie = policyObj?.optBoolean("require_selfie", false) ?: false,
            )
            val readinessObj = data.optJSONObject("readiness")
            val isReady = readinessObj?.optBoolean("ready", false) ?: false
            val breakObj = data.optJSONObject("break")
            val breakStatus = AttendanceBreakStatus(
                enabled = breakObj?.optBoolean("enabled", false) ?: false,
                breakOpen = breakObj?.optBoolean("break_open", false) ?: false,
                breakStarted = breakObj?.optBoolean("break_started", false) ?: false,
                breakEnded = breakObj?.optBoolean("break_ended", false) ?: false,
                breakType = breakObj?.optString("break_type")?.takeIf { it.isNotBlank() && it != "null" },
                name = breakObj?.optString("name")?.takeIf { it.isNotBlank() && it != "null" },
                minMinutes = if (breakObj?.has("min_minutes") == true && !breakObj.isNull("min_minutes")) breakObj.optInt("min_minutes") else null,
                maxMinutes = if (breakObj?.has("max_minutes") == true && !breakObj.isNull("max_minutes")) breakObj.optInt("max_minutes") else null,
                startTime = breakObj?.optString("start_time")?.takeIf { it.isNotBlank() && it != "null" },
                endTime = breakObj?.optString("end_time")?.takeIf { it.isNotBlank() && it != "null" },
            )
            val otObj = data.optJSONObject("overtime_policy")
            val overtimePolicy = AttendanceOvertimePolicy(
                allowPostCheckoutApproval = otObj?.optBoolean("allow_post_checkout_approval", false) ?: false,
                allowPostDutyApproval = otObj?.optBoolean("allow_post_duty_approval", false) ?: false,
                allowEmergencyUnscheduledCheckin = otObj?.optBoolean("allow_emergency_unscheduled_checkin", false) ?: false,
                dutyShortfallToleranceMinutes = otObj?.optInt("duty_shortfall_tolerance_minutes", 0) ?: 0,
                dutyMaximumMinutes = otObj?.optInt("duty_maximum_minutes", 0) ?: 0,
                emergencyCheckinAvailable = otObj?.optBoolean("emergency_checkin_available", false) ?: false,
            )
            MobileResult.Success(
                AttendanceTodayContext(
                    date = data.optString("date"),
                    dutyStatus = duty,
                    checkinTime = data.optString("checkin_time").takeIf { it.isNotBlank() },
                    checkoutTime = data.optString("checkout_time").takeIf { it.isNotBlank() },
                    site = site,
                    shift = shift,
                    policy = policy,
                    ready = isReady,
                    workMode = data.optString("work_mode").takeIf { it.isNotBlank() },
                    workModeLabel = data.optString("work_mode_label").takeIf { it.isNotBlank() },
                    requiresSiteGeofence = data.optBoolean("requires_site_geofence", true),
                    jobTitle = data.optString("job_title", ""),
                    breakStatus = breakStatus,
                    overtimePolicy = overtimePolicy,
                )
            )
        }


    override fun getLogisticsReport(
        accessToken: String,
        deviceSessionId: String
    ): MobileResult<id.my.feira.app.hris.mobile.attendance.LogisticsReport?> {
        return employeeRequest("GET", "/me/logistics", null, accessToken, deviceSessionId).map { data ->
            if (!data.optBoolean("found", false)) {
                null
            } else {
                val c = data.optJSONObject("checklist") ?: return@map null
                val feeObj = c.optJSONObject("registration_fee")
                val feeInfo = if (feeObj != null) {
                    id.my.feira.app.hris.mobile.attendance.RegistrationFeeInfo(
                        totalFee = feeObj.optDouble("total_fee", 0.0),
                        downPayment = feeObj.optDouble("down_payment", 0.0),
                        remainingBalance = feeObj.optDouble("remaining_balance", 0.0),
                        monthlyInstallment = feeObj.optDouble("monthly_installment", 0.0),
                        installmentCount = feeObj.optInt("installment_count", 0),
                        deductionStartPeriod = feeObj.optString("deduction_start_period", ""),
                        paymentDate = feeObj.optString("payment_date", ""),
                        dutyStartDate = feeObj.optString("duty_start_date", ""),
                        cashierName = feeObj.optString("cashier_name", ""),
                        receiverName = feeObj.optString("receiver_name", ""),
                        hrdOfficerName = feeObj.optString("hrd_officer_name", ""),
                        status = feeObj.optString("status", "ACTIVE"),
                        payrollComponentId = feeObj.optLong("payroll_component_id").takeIf { it > 0 },
                    )
                } else {
                    id.my.feira.app.hris.mobile.attendance.RegistrationFeeInfo()
                }

                val itemsArr = c.optJSONArray("logistics_items")
                val itemsList = mutableListOf<id.my.feira.app.hris.mobile.attendance.LogisticsItem>()
                if (itemsArr != null) {
                    for (i in 0 until itemsArr.length()) {
                        val itObj = itemsArr.optJSONObject(i) ?: continue
                        itemsList.add(
                            id.my.feira.app.hris.mobile.attendance.LogisticsItem(
                                id = itObj.optLong("id", 0),
                                category = itObj.optString("category", ""),
                                itemCode = itObj.optString("item_code", ""),
                                itemName = itObj.optString("item_name", ""),
                                size = itObj.optString("size", ""),
                                quantity = itObj.optInt("quantity", 0),
                                receivedStatus = itObj.optString("received_status", "SHORTAGE"),
                                notes = itObj.optString("notes", ""),
                            )
                        )
                    }
                }

                val docsArr = c.optJSONArray("admin_docs")
                val docsList = mutableListOf<id.my.feira.app.hris.mobile.attendance.RecruitmentAdminDoc>()
                if (docsArr != null) {
                    for (i in 0 until docsArr.length()) {
                        val dObj = docsArr.optJSONObject(i) ?: continue
                        docsList.add(
                            id.my.feira.app.hris.mobile.attendance.RecruitmentAdminDoc(
                                docCode = dObj.optString("doc_code", ""),
                                docName = dObj.optString("doc_name", ""),
                                isChecked = dObj.optInt("is_checked", 0) == 1,
                                notes = dObj.optString("notes", ""),
                            )
                        )
                    }
                }

                val shortageArr = c.optJSONArray("shortage_items")
                val shortageList = mutableListOf<String>()
                if (shortageArr != null) {
                    for (i in 0 until shortageArr.length()) {
                        shortageList.add(shortageArr.optString(i))
                    }
                }

                id.my.feira.app.hris.mobile.attendance.LogisticsReport(
                    id = c.optLong("id", 0),
                    candidateName = c.optString("candidate_name", ""),
                    projectName = c.optString("project_name", ""),
                    positionName = c.optString("position_name", ""),
                    formDate = c.optString("form_date", ""),
                    completenessStatus = c.optString("completeness_status", "KURANG"),
                    operationalInductionPassed = c.optInt("operational_induction_passed", 0) == 1,
                    inductionDate = c.optString("induction_date", ""),
                    notes = c.optString("notes", ""),
                    shortageItems = shortageList,
                    registrationFee = feeInfo,
                    items = itemsList,
                    adminDocs = docsList,
                )
            }
        }
    }

    override fun attendanceCheckin(accessToken: String, deviceSessionId: String, request: AttendanceSubmitRequest): MobileResult<AttendanceReceipt> {
        val payload = JSONObject().apply {
            request.asPayloadMap().forEach { (key, value) -> put(key, value) }
        }
        return request("POST", "/attendance/checkin", payload, accessToken, deviceSessionId).flatMap(::parseAttendanceReceipt)
    }

    override fun attendanceCheckout(accessToken: String, deviceSessionId: String, request: AttendanceSubmitRequest): MobileResult<AttendanceReceipt> {
        val payload = JSONObject().apply {
            request.asPayloadMap().forEach { (key, value) -> put(key, value) }
        }
        return request("POST", "/attendance/checkout", payload, accessToken, deviceSessionId).flatMap(::parseAttendanceReceipt)
    }

    override fun submitOnboardingPhoto(
        email: String,
        tempPassword: String,
        photoBytes: ByteArray,
    ): MobileResult<Unit> {
        val fields = mapOf(
            "email" to email.trim(),
            "password" to tempPassword,
            "capture_source" to "camera",
        )
        return when (val res = requestMultipartWithEnvelope("/auth/onboarding/photo", fields, "photo", "selfie.jpg", photoBytes)) {
            is EnvelopeResponse.Success -> MobileResult.Success(Unit)
            is EnvelopeResponse.Error -> MobileResult.Failure(
                MobileApiError(
                    code = res.envelope.optString("code", "REQUEST_FAILED"),
                    message = res.envelope.optString("message", "Gagal mengunggah foto selfie."),
                    retryable = res.envelope.optBoolean("retryable", res.status == 429 || res.status >= 500),
                    extra = res.envelope,
                )
            )
            is EnvelopeResponse.Failure -> MobileResult.Failure(res.error)
        }
    }

    override fun submitOnboardingPassword(
        email: String,
        currentPassword: String,
        newPassword: String,
        newPassword2: String,
        installationId: String,
    ): MobileResult<MobileTokenPair> {
        val payload = JSONObject().apply {
            put("email", email.trim())
            if (currentPassword.isNotBlank()) {
                put("current_password", currentPassword)
            }
            put("new_password", newPassword)
            put("new_password2", newPassword2)
            put("login_attempt_id", UUID.randomUUID().toString())
            put("device", JSONObject().apply {
                put("installation_id", installationId)
                put("label", "${Build.MANUFACTURER} ${Build.MODEL}".take(120))
                put("os_version", Build.VERSION.RELEASE.take(40))
            })
        }
        return request("POST", "/auth/onboarding/password", payload, null, null).flatMap(::tokenPair)
    }

    override fun signup(
        request: SignupRequest,
        installationId: String,
    ): MobileResult<MobileTokenPair> {
        val deviceJson = JSONObject().apply {
            put("installation_id", installationId)
            put("label", "${Build.MANUFACTURER} ${Build.MODEL}".take(120))
            put("os_version", Build.VERSION.RELEASE.take(40))
        }.toString()
        val fields = mapOf(
            "company_code" to request.companyCode.trim(),
            "invite_code" to request.inviteCode.trim(),
            "login_type" to request.loginType,
            "identifier" to request.identifier.trim(),
            "password" to request.password,
            "password2" to request.password2,
            "device" to deviceJson,
        )
        return when (val res = requestMultipartWithEnvelope("/auth/signup", fields, "selfie", "selfie.jpg", request.selfieBytes)) {
            is EnvelopeResponse.Success -> tokenPair(res.data)
            is EnvelopeResponse.Error -> MobileResult.Failure(
                MobileApiError(
                    code = res.envelope.optString("code", "SIGNUP_FAILED"),
                    message = res.envelope.optString("message", "Pendaftaran akun gagal."),
                    retryable = res.envelope.optBoolean("retryable", res.status == 429 || res.status >= 500),
                    extra = res.envelope,
                )
            )
            is EnvelopeResponse.Failure -> MobileResult.Failure(res.error)
        }
    }

    override fun forgotPassword(
        identifier: String,
        loginType: String,
        method: String,
    ): MobileResult<String> {
        val payload = JSONObject().apply {
            put("identifier", identifier.trim())
            put("login_type", loginType)
            put("method", method)
        }
        return request("POST", "/auth/forgot", payload, null, null).map { data ->
            data.optString("message", "Instruksi pemulihan kata sandi telah dikirim.")
        }
    }

    override fun resetPassword(
        token: String,
        newPassword: String,
        newPassword2: String,
    ): MobileResult<String> {
        val payload = JSONObject().apply {
            put("token", token.trim())
            put("new_password", newPassword)
            put("new_password2", newPassword2)
        }
        return request("POST", "/auth/reset_password", payload, null, null).map { data ->
            data.optString("message", "Kata sandi berhasil diperbarui.")
        }
    }

    private fun parseAttendanceReceipt(data: JSONObject): MobileResult<AttendanceReceipt> =
        MobileResult.Success(
            AttendanceReceipt(
                receiptId = data.optString("receipt_id"),
                clientEventId = data.optString("client_event_id"),
                serverEventId = data.optLong("server_event_id").takeIf { it > 0 },
                action = data.optString("action"),
                status = data.optString("status"),
                occurredAt = data.optString("occurred_at"),
                date = data.optString("date").takeIf { it.isNotBlank() },
                time = data.optString("time").takeIf { it.isNotBlank() },
                siteName = data.optString("site_name").takeIf { it.isNotBlank() },
                message = data.optString("message", "Presensi berhasil dicatat."),
            )
        )

    private sealed interface EnvelopeResponse {
        data class Success(val data: JSONObject, val envelope: JSONObject) : EnvelopeResponse
        data class Error(val status: Int, val envelope: JSONObject) : EnvelopeResponse
        data class Failure(val error: MobileApiError) : EnvelopeResponse
    }

    private fun request(
        method: String,
        path: String,
        body: JSONObject?,
        accessToken: String?,
        sessionId: String?,
    ): MobileResult<JSONObject> = when (val res = requestWithEnvelope(method, path, body, accessToken, sessionId)) {
        is EnvelopeResponse.Success -> MobileResult.Success(res.data)
        is EnvelopeResponse.Error -> MobileResult.Failure(
            MobileApiError(
                code = res.envelope.optString("code", "REQUEST_FAILED"),
                message = res.envelope.optString("message", "Permintaan tidak dapat diproses."),
                retryable = res.envelope.optBoolean("retryable", res.status == 429 || res.status >= 500),
                extra = res.envelope,
            ),
        )
        is EnvelopeResponse.Failure -> MobileResult.Failure(res.error)
    }

    private fun requestMultipartWithEnvelope(
        path: String,
        fields: Map<String, String>,
        fileFieldName: String,
        fileName: String,
        fileBytes: ByteArray,
        mimeType: String = "image/jpeg",
        accessToken: String? = null,
        sessionId: String? = null,
    ): EnvelopeResponse = runCatching {
        require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            "HRIS URL harus diawali http:// atau https://."
        }
        // Keep the boundary within the HTTP token character set. An unquoted
        // boundary containing '=' is rejected by Werkzeug, leaving form/files empty.
        val boundary = "HrisBoundary${UUID.randomUUID().toString().replace("-", "")}"
        val connection = (URL("$baseUrl/api/v1/mobile$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 20_000
            doInput = true
            doOutput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-Mobile-API-Version", "1")
            setRequestProperty("X-Mobile-Platform", "android")
            setRequestProperty("X-Mobile-App-Version", BuildConfig.VERSION_NAME)
            setRequestProperty("X-Mobile-Build", BuildConfig.VERSION_CODE.toString())
            if (accessToken != null) setRequestProperty("Authorization", "Bearer $accessToken")
            if (sessionId != null) setRequestProperty("X-Mobile-Device-Session-ID", sessionId)
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        connection.outputStream.use { out ->
            val crlf = "\r\n"
            for ((key, value) in fields) {
                out.write(("--$boundary$crlf").toByteArray(StandardCharsets.UTF_8))
                out.write(("Content-Disposition: form-data; name=\"$key\"$crlf$crlf").toByteArray(StandardCharsets.UTF_8))
                out.write(value.toByteArray(StandardCharsets.UTF_8))
                out.write(crlf.toByteArray(StandardCharsets.UTF_8))
            }
            out.write(("--$boundary$crlf").toByteArray(StandardCharsets.UTF_8))
            out.write(("Content-Disposition: form-data; name=\"$fileFieldName\"; filename=\"$fileName\"$crlf").toByteArray(StandardCharsets.UTF_8))
            out.write(("Content-Type: $mimeType$crlf$crlf").toByteArray(StandardCharsets.UTF_8))
            out.write(fileBytes)
            out.write(crlf.toByteArray(StandardCharsets.UTF_8))
            out.write(("--$boundary--$crlf").toByteArray(StandardCharsets.UTF_8))
            out.flush()
        }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val raw = try {
            stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            connection.disconnect()
        }
        val envelope = runCatching { JSONObject(raw) }.getOrElse {
            val msg = if (status >= 500) {
                "Terjadi kesalahan server HRIS (HTTP $status). Hubungi admin."
            } else if (raw.isNotBlank()) {
                "Respons server tidak valid (HTTP $status)."
            } else {
                "Respons server kosong (HTTP $status)."
            }
            return EnvelopeResponse.Failure(MobileApiError("INVALID_RESPONSE", msg, status >= 500))
        }
        if (status in 200..299 && envelope.optBoolean("ok", false)) {
            EnvelopeResponse.Success(envelope.optJSONObject("data") ?: JSONObject(), envelope)
        } else {
            EnvelopeResponse.Error(status, envelope)
        }
    }.getOrElse { cause ->
        EnvelopeResponse.Failure(networkError(cause))
    }

    private fun requestWithEnvelope(
        method: String,
        path: String,
        body: JSONObject?,
        accessToken: String?,
        sessionId: String?,
    ): EnvelopeResponse = runCatching {
        require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
            "HRIS URL harus diawali http:// atau https://."
        }
        val connection = (URL("$baseUrl/api/v1/mobile$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
            if (path == "/me/profile-photo") instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 15_000
            doInput = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-Mobile-API-Version", "1")
            setRequestProperty("X-Mobile-Platform", "android")
            setRequestProperty("X-Mobile-App-Version", BuildConfig.VERSION_NAME)
            setRequestProperty("X-Mobile-Build", BuildConfig.VERSION_CODE.toString())
            if (accessToken != null) setRequestProperty("Authorization", "Bearer $accessToken")
            if (sessionId != null) setRequestProperty("X-Mobile-Device-Session-ID", sessionId)
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                outputStream.use { output -> output.write(body.toString().toByteArray(StandardCharsets.UTF_8)) }
            }
        }
        val status = connection.responseCode
        val stream = if (status in 200..299) connection.inputStream else connection.errorStream
        val raw = try {
            stream?.bufferedReader()?.use { reader ->
                val maxChars = if (path == "/me/profile-photo") 200_000 else null
                if (maxChars == null) reader.readText() else {
                    val text = StringBuilder()
                    val buffer = CharArray(4096)
                    while (true) {
                        val count = reader.read(buffer)
                        if (count < 0) break
                        require(text.length + count <= maxChars) { "Profile response exceeds limit" }
                        text.append(buffer, 0, count)
                    }
                    text.toString()
                }
            }.orEmpty()
        } finally {
            connection.disconnect()
        }
        val envelope = runCatching { JSONObject(raw) }.getOrElse {
            val msg = if (status >= 500) {
                "Terjadi kesalahan server HRIS (HTTP $status). Hubungi admin."
            } else if (raw.isNotBlank()) {
                "Respons server tidak valid (HTTP $status)."
            } else {
                "Respons server kosong (HTTP $status)."
            }
            return EnvelopeResponse.Failure(MobileApiError("INVALID_RESPONSE", msg, status >= 500))
        }
        if (status in 200..299 && envelope.optBoolean("ok", false)) {
            EnvelopeResponse.Success(envelope.optJSONObject("data") ?: JSONObject(), envelope)
        } else {
            EnvelopeResponse.Error(status, envelope)
        }
    }.getOrElse { cause ->
        EnvelopeResponse.Failure(networkError(cause))
    }

    private fun networkError(cause: Throwable): MobileApiError {
        val allCauses = generateSequence(cause) { it.cause }.toList()
        val root = allCauses.last()
        val hasSslIssue = allCauses.any { it is SSLException || it is java.security.GeneralSecurityException }
        val loopbackDebug = BuildConfig.DEBUG && (
            baseUrl.startsWith("http://127.0.0.1") ||
                baseUrl.startsWith("https://127.0.0.1") ||
                baseUrl.startsWith("http://localhost") ||
                baseUrl.startsWith("https://localhost")
            )
        val message = when {
            loopbackDebug && root is ConnectException ->
                "Server HRIS lokal belum terhubung. Aktifkan backend dan sambungkan ulang USB debugging."
            root is SocketTimeoutException ->
                "Koneksi ke HRIS melewati batas waktu. Periksa jaringan lalu coba lagi."
            root is UnknownHostException ->
                "Alamat server HRIS tidak ditemukan. Periksa jaringan lalu coba lagi."
            hasSslIssue ->
                "Koneksi aman ke HRIS gagal diverifikasi. Hubungi administrator."
            else -> "Tidak dapat menghubungi HRIS saat ini."
        }
        return MobileApiError("NETWORK_UNAVAILABLE", message, true)
    }

    private fun tokenPair(data: JSONObject): MobileResult<MobileTokenPair> {
        val access = data.optString("access_token")
        val refresh = data.optString("refresh_token")
        val session = data.optString("device_session_id")
        if (!access.startsWith("ma_") || !refresh.startsWith("mr_") || !session.startsWith("ms_")) {
            return MobileResult.Failure(MobileApiError("INVALID_TOKEN_RESPONSE", "Respons sesi tidak valid.", false))
        }
        return MobileResult.Success(
            MobileTokenPair(
                accessToken = access,
                refreshToken = refresh,
                accessExpiresAt = data.optString("access_expires_at"),
                refreshIdleExpiresAt = data.optString("refresh_idle_expires_at"),
                refreshAbsoluteExpiresAt = data.optString("refresh_absolute_expires_at"),
                deviceSessionId = session,
            ),
        )
    }
}

internal inline fun <T, R> MobileResult<T>.map(transform: (T) -> R): MobileResult<R> = when (this) {
    is MobileResult.Success -> MobileResult.Success(transform(value))
    is MobileResult.Failure -> this
}

internal inline fun <T, R> MobileResult<T>.flatMap(transform: (T) -> MobileResult<R>): MobileResult<R> = when (this) {
    is MobileResult.Success -> transform(value)
    is MobileResult.Failure -> this
}
