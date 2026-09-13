package id.my.feira.app.hris.mobile.auth

import android.os.Build
import id.my.feira.app.hris.mobile.BuildConfig
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.UUID

interface MobileApi {
    fun login(email: String, password: String, installationId: String): MobileResult<MobileTokenPair>
    fun refresh(credential: MobileTokenPair): MobileResult<MobileTokenPair>
    fun logout(credential: MobileTokenPair): MobileResult<Unit>
    fun bootstrap(accessToken: String, deviceSessionId: String): MobileResult<BootstrapSnapshot>
}

class HttpMobileApi(private val configuredBaseUrl: String) : MobileApi {
    private val baseUrl = configuredBaseUrl.trim().removeSuffix("/")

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

    private fun request(
        method: String,
        path: String,
        body: JSONObject?,
        accessToken: String?,
        sessionId: String?,
    ): MobileResult<JSONObject> = runCatching {
        require(baseUrl.startsWith("https://")) { "HRIS debug URL harus HTTPS dan dikonfigurasi lokal." }
        val connection = (URL("$baseUrl/api/v1/mobile$path").openConnection() as HttpURLConnection).apply {
            requestMethod = method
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
        connection.useResponse()
    }.getOrElse {
        MobileResult.Failure(MobileApiError("NETWORK_UNAVAILABLE", "Tidak dapat menghubungi HRIS saat ini.", true))
    }

    private fun HttpURLConnection.useResponse(): MobileResult<JSONObject> {
        val status = responseCode
        val stream = if (status in 200..299) inputStream else errorStream
        val raw = stream?.bufferedReader()?.use(BufferedReader::readText).orEmpty()
        disconnect()
        val envelope = runCatching { JSONObject(raw) }.getOrElse {
            return MobileResult.Failure(MobileApiError("INVALID_RESPONSE", "Respons HRIS tidak dapat diproses.", status >= 500))
        }
        if (envelope.optBoolean("ok", false)) {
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
