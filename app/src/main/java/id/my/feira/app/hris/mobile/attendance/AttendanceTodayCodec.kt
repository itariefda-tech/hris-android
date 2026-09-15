package id.my.feira.app.hris.mobile.attendance

import org.json.JSONObject

/** Private encrypted cache serialization, never an authorization decision. */
object AttendanceTodayCodec {
    fun encode(value: AttendanceTodayContext): String = JSONObject().apply {
        put("date", value.date); put("duty", value.dutyStatus.name); put("in", value.checkinTime); put("out", value.checkoutTime)
        put("ready", value.ready)
        put("gps", value.policy.allowGps); put("qr", value.policy.allowQr); put("selfie", value.policy.requireSelfie)
        value.site?.let { put("site", JSONObject().put("id", it.id).put("name", it.name).put("lat", it.lat).put("lng", it.lng).put("radius", it.radiusMeters)) }
        value.shift?.let { put("shift", JSONObject().put("name", it.name).put("start", it.startTime).put("end", it.endTime)) }
    }.toString()
    fun decode(raw: String): AttendanceTodayContext? = runCatching {
        val json = JSONObject(raw)
        val site = json.optJSONObject("site")
        val shift = json.optJSONObject("shift")
        AttendanceTodayContext(json.getString("date"), DutyStatus.valueOf(json.getString("duty")),
            json.optString("in").takeIf { it.isNotBlank() }, json.optString("out").takeIf { it.isNotBlank() },
            site?.let { AttendanceSite(it.optLong("id"), it.optString("name"), it.optDouble("lat").takeIf { n -> n.isFinite() },
                it.optDouble("lng").takeIf { n -> n.isFinite() }, it.optDouble("radius", 100.0)) },
            shift?.let { AttendanceShift(it.optString("name"), it.optString("start"), it.optString("end")) },
            AttendancePolicy(json.optBoolean("gps"), json.optBoolean("qr"), json.optBoolean("selfie")), json.optBoolean("ready"))
    }.getOrNull()
}
