package id.my.feira.app.hris.mobile.auth

import android.os.Build
import id.my.feira.app.hris.mobile.BuildConfig
import id.my.feira.app.hris.mobile.attendance.AttendancePolicy
import id.my.feira.app.hris.mobile.attendance.AttendanceReceipt
import id.my.feira.app.hris.mobile.attendance.AttendanceShift
import id.my.feira.app.hris.mobile.attendance.AttendanceSite
import id.my.feira.app.hris.mobile.attendance.AttendanceSubmitRequest
import id.my.feira.app.hris.mobile.attendance.AttendanceTodayContext
import id.my.feira.app.hris.mobile.attendance.DutyStatus
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.net.URL
import java.nio.charset.StandardCharsets
import javax.net.ssl.SSLException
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
    fun getAttendanceToday(accessToken: String, deviceSessionId: String): MobileResult<AttendanceTodayContext> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Not implemented", false))
    fun attendanceCheckin(accessToken: String, deviceSessionId: String, request: AttendanceSubmitRequest): MobileResult<AttendanceReceipt> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Not implemented", false))
    fun attendanceCheckout(accessToken: String, deviceSessionId: String, request: AttendanceSubmitRequest): MobileResult<AttendanceReceipt> =
        MobileResult.Failure(MobileApiError("UNSUPPORTED", "Not implemented", false))
}

class HttpMobileApi(private val configuredBaseUrl: String) : MobileApi {
    private val baseUrl = configuredBaseUrl.trim().removeSuffix("/")
    override fun employeeRequest(method: String, path: String, body: JSONObject?, accessToken: String, sessionId: String): MobileResult<JSONObject> =
        request(method, path, body, accessToken, sessionId)

    override fun getProfilePhoto(accessToken: String, deviceSessionId: String): MobileResult<ByteArray?> =
        request("GET", "/me/profile-photo", null, accessToken, deviceSessionId).flatMap(ProfilePhotoCodec::decode)

    override fun login(email: String, password: String, installationId: String): MobileResult<MobileTokenPair> {
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
            put("login_attempt_id", UUID.randomUUID().toString())
            put("device", JSONObject().apply {
                put("installation_id", installationId)
                put("label", "${Build.MANUFACTURER} ${Build.MODEL}".take(120))
                put("os_version", Build.VERSION.RELEASE.take(40))
            })
        }
        return request("POST", "/auth/login", payload, null, null).flatMap(::tokenPair)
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
                )
            )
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

    private fun request(
        method: String,
        path: String,
        body: JSONObject?,
        accessToken: String?,
        sessionId: String?,
    ): MobileResult<JSONObject> = runCatching {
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
        connection.useResponse(maxChars = if (path == "/me/profile-photo") 200_000 else null)
    }.getOrElse { cause ->
        MobileResult.Failure(networkError(cause))
    }

    private fun networkError(cause: Throwable): MobileApiError {
        val root = generateSequence(cause) { it.cause }.last()
        val loopbackDebug = BuildConfig.DEBUG && (
            baseUrl.startsWith("http://127.0.0.1") ||
                baseUrl.startsWith("http://localhost")
            )
        val message = when {
            loopbackDebug && root is ConnectException ->
                "Server HRIS lokal belum terhubung. Aktifkan backend dan sambungkan ulang USB debugging."
            root is SocketTimeoutException ->
                "Koneksi ke HRIS melewati batas waktu. Periksa jaringan lalu coba lagi."
            root is UnknownHostException ->
                "Alamat server HRIS tidak ditemukan. Periksa jaringan lalu coba lagi."
            root is SSLException ->
                "Koneksi aman ke HRIS gagal diverifikasi. Hubungi administrator."
            else -> "Tidak dapat menghubungi HRIS saat ini."
        }
        return MobileApiError("NETWORK_UNAVAILABLE", message, true)
    }

    private fun HttpURLConnection.useResponse(maxChars: Int? = null): MobileResult<JSONObject> {
        val status = responseCode
        val stream = if (status in 200..299) inputStream else errorStream
        val raw = try {
            stream?.bufferedReader()?.use { reader ->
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
            disconnect()
        }
        val envelope = runCatching { JSONObject(raw) }.getOrElse {
            return MobileResult.Failure(MobileApiError("INVALID_RESPONSE", "Respons HRIS tidak dapat diproses.", status >= 500))
        }
        if (status in 200..299 && envelope.optBoolean("ok", false)) {
            return MobileResult.Success(envelope.optJSONObject("data") ?: JSONObject())
        }
        return MobileResult.Failure(
            MobileApiError(
                code = envelope.optString("code", "REQUEST_FAILED"),
                message = envelope.optString("message", "Permintaan tidak dapat diproses."),
                retryable = envelope.optBoolean("retryable", status == 429 || status >= 500),
            ),
        )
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
