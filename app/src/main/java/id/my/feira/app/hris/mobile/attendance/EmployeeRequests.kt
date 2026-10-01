package id.my.feira.app.hris.mobile.attendance

import id.my.feira.app.hris.mobile.auth.MobileApiError
import id.my.feira.app.hris.mobile.auth.MobileResult
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.UUID

internal fun leaveRequestLabel(kind: String?, fallback: String): String = when (kind?.lowercase()?.takeUnless { it.isBlank() || it == "null" } ?: fallback.lowercase()) {
    "annual", "annual_leave", "cuti", "cuti_tahunan" -> "Cuti"
    "sick", "sick_leave", "sakit" -> "Sakit"
    "permission", "izin", "absence" -> "Izin"
    "special", "special_leave", "cuti_khusus" -> "Izin Khusus"
    "unpaid", "unpaid_leave" -> "Izin Tanpa Upah"
    "late_arrival" -> "Izin Terlambat"
    "early_departure" -> "Izin Pulang Cepat"
    else -> "Izin / Cuti"
}

internal fun regularizationLabel(type: String): String = when (type.lowercase()) {
    "missing_checkin" -> "Error-In"
    "missing_checkout" -> "Error-Out"
    "update_checkin" -> "Correct-In"
    "update_checkout" -> "Correct-Out"
    "missing_punch" -> "Presensi Terlewat"
    "update_event" -> "Koreksi Jam"
    else -> "Koreksi Presensi"
}

internal data class StandardRegularizationReason(
    val code: String,
    val label: String,
    val description: String,
)

internal val STANDARDIZED_REGULARIZATION_REASONS = listOf(
    StandardRegularizationReason("error_device", "1. Error device", "Kendala aplikasi / smartphone"),
    StandardRegularizationReason("error_gps", "2. Error GPS", "Sinyal lokasi / GPS jumping"),
    StandardRegularizationReason("error_selfie", "3. Error selfie", "Kamera gagal memproses foto wajah"),
    StandardRegularizationReason("forgot", "4. Lupa", "Terlupa melakukan presensi"),
    StandardRegularizationReason("no_device", "5. Tidak ada device", "Baterai habis / perangkat rusak / tertinggal"),
    StandardRegularizationReason("other", "6. Lainnya", "Alasan operasional atau keadaan khusus lainnya"),
)

internal fun resolveRegularizationType(direction: String, condition: String): String =
    when (direction.lowercase() to condition.lowercase()) {
        "in" to "error" -> "missing_checkin"
        "out" to "error" -> "missing_checkout"
        "in" to "correct" -> "update_checkin"
        else -> "update_checkout"
    }

internal fun formatStandardizedReason(reasonCode: String, customDetail: String = ""): String =
    when (reasonCode.lowercase()) {
        "error_device" -> "[Error device]"
        "error_gps" -> "[Error GPS]"
        "error_selfie" -> "[Error selfie]"
        "forgot" -> "[Lupa]"
        "no_device" -> "[Tidak ada device]"
        "other" -> if (customDetail.isNotBlank()) "[Lainnya] ${customDetail.trim()}" else "[Lainnya]"
        else -> if (customDetail.isNotBlank()) customDetail.trim() else "[Error device]"
    }

internal fun requestStatusLabel(status: String): String = when (status.uppercase()) {
    "APPROVED" -> "Disetujui ✓"
    "REJECTED" -> "Ditolak"
    "PENDING" -> "Menunggu Review"
    "DRAFT" -> "Draft"
    "CANCELLED", "CANCELED" -> "Dibatalkan"
    else -> "Status belum dikenali"
}

/** Stop reading as soon as the upload limit is exceeded, before Base64 allocation. */
internal fun InputStream.readRequestAttachment(): ByteArray {
    val limit = 2 * 1024 * 1024
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer, 0, minOf(buffer.size, limit + 1 - output.size()))
        if (count < 0) break
        output.write(buffer, 0, count)
        require(output.size() <= limit) { "Ukuran dokumen maksimal 2 MB." }
    }
    require(output.size() > 0) { "Dokumen kosong tidak dapat dilampirkan." }
    return output.toByteArray()
}

/** Persists an attempted online request before transport; retries reuse its exact body. */
internal class EmployeeRequestSubmission(
    private val load: () -> String?,
    private val save: (String) -> Unit,
    private val send: (JSONObject) -> MobileResult<JSONObject>,
) {
    fun pending(): JSONObject? = load()?.takeIf { it.isNotBlank() }?.let(::JSONObject)

    fun submit(candidate: JSONObject): MobileResult<JSONObject> {
        val body = try {
            (pending() ?: JSONObject(candidate.toString()).put("client_event_id", UUID.randomUUID().toString()))
                .also { save(it.toString()) }
        } catch (_: Exception) {
            return MobileResult.Failure(MobileApiError(
                "LOCAL_STORAGE_UNAVAILABLE", "Pengajuan belum dapat disimpan di perangkat. Coba lagi.", true,
            ))
        }
        val result = send(JSONObject(body.toString()))
        val terminal = result is MobileResult.Success ||
            (result is MobileResult.Failure && !result.error.retryable &&
                result.error.code in setOf("VALIDATION_FAILED", "CAPABILITY_DISABLED", "FORBIDDEN"))
        if (terminal) {
            try {
                save("")
            } catch (_: Exception) {
                // Retain the submitted ID until its result can be safely acknowledged locally.
                return MobileResult.Failure(MobileApiError(
                    "LOCAL_STORAGE_UNAVAILABLE", "Hasil diterima, tetapi belum tersimpan di perangkat. Periksa / kirim ulang.", true,
                ))
            }
        }
        return result
    }
}
