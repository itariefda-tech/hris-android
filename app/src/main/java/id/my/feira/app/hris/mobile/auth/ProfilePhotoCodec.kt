package id.my.feira.app.hris.mobile.auth

import org.json.JSONObject
import java.util.Base64

/** Bounded thumbnail only; never persist the profile response in the bootstrap cache. */
internal object ProfilePhotoCodec {
    fun decode(data: JSONObject): MobileResult<ByteArray?> {
        if (data.opt("available") == false) return MobileResult.Success(null)
        if (data.opt("available") != true || data.optString("mime_type") != "image/jpeg") return invalid()
        val encoded = data.opt("image_base64") as? String ?: return invalid()
        if (encoded.isEmpty() || encoded.length > 174764) return invalid()
        val bytes = runCatching { Base64.getDecoder().decode(encoded) }.getOrNull() ?: return invalid()
        if (bytes.size !in 3..131072 || bytes[0] != 0xff.toByte() || bytes[1] != 0xd8.toByte()) return invalid()
        return MobileResult.Success(bytes)
    }

    private fun invalid() = MobileResult.Failure(
        MobileApiError("INVALID_PROFILE_PHOTO", "Foto profil belum dapat dimuat.", false),
    )
}
