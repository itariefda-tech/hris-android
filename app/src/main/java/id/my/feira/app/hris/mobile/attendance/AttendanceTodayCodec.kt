package id.my.feira.app.hris.mobile.attendance

import org.json.JSONObject

/** Private encrypted cache serialization, never an authorization decision. */
object AttendanceTodayCodec {
    fun encode(value: AttendanceTodayContext): String = JSONObject().apply {
        put("date", value.date); put("duty", value.dutyStatus.name); put("in", value.checkinTime); put("out", value.checkoutTime)
        put("ready", value.ready)
        put("gps", value.policy.allowGps); put("qr", value.policy.allowQr); put("selfie", value.policy.requireSelfie)
        value.workMode?.let { put("work_mode", it) }
        value.workModeLabel?.let { put("work_mode_label", it) }
        put("geofence", value.requiresSiteGeofence)
        value.site?.let { put("site", JSONObject().put("id", it.id).put("name", it.name).put("lat", it.lat).put("lng", it.lng).put("radius", it.radiusMeters)) }
        value.shift?.let { put("shift", JSONObject().put("name", it.name).put("start", it.startTime).put("end", it.endTime)) }
        put("break", JSONObject()
            .put("enabled", value.breakStatus.enabled)
            .put("break_open", value.breakStatus.breakOpen)
            .put("break_started", value.breakStatus.breakStarted)
            .put("break_ended", value.breakStatus.breakEnded)
            .put("break_type", value.breakStatus.breakType)
            .put("name", value.breakStatus.name)
            .put("min_minutes", value.breakStatus.minMinutes)
            .put("max_minutes", value.breakStatus.maxMinutes)
            .put("start_time", value.breakStatus.startTime)
            .put("end_time", value.breakStatus.endTime))
        put("overtime_policy", JSONObject()
            .put("allow_post_checkout_approval", value.overtimePolicy.allowPostCheckoutApproval)
            .put("allow_post_duty_approval", value.overtimePolicy.allowPostDutyApproval)
            .put("allow_emergency_unscheduled_checkin", value.overtimePolicy.allowEmergencyUnscheduledCheckin)
            .put("duty_shortfall_tolerance_minutes", value.overtimePolicy.dutyShortfallToleranceMinutes)
            .put("duty_maximum_minutes", value.overtimePolicy.dutyMaximumMinutes)
            .put("emergency_checkin_available", value.overtimePolicy.emergencyCheckinAvailable))
    }.toString()

    fun decode(raw: String): AttendanceTodayContext? = runCatching {
        val json = JSONObject(raw)
        val site = json.optJSONObject("site")
        val shift = json.optJSONObject("shift")
        val brk = json.optJSONObject("break")
        val ot = json.optJSONObject("overtime_policy")
        AttendanceTodayContext(
            date = json.getString("date"),
            dutyStatus = DutyStatus.valueOf(json.getString("duty")),
            checkinTime = json.optString("in").takeIf { it.isNotBlank() },
            checkoutTime = json.optString("out").takeIf { it.isNotBlank() },
            site = site?.let { AttendanceSite(it.optLong("id"), it.optString("name"), it.optDouble("lat").takeIf { n -> n.isFinite() },
                it.optDouble("lng").takeIf { n -> n.isFinite() }, it.optDouble("radius", 100.0)) },
            shift = shift?.let { AttendanceShift(it.optString("name"), it.optString("start"), it.optString("end")) },
            policy = AttendancePolicy(json.optBoolean("gps"), json.optBoolean("qr"), json.optBoolean("selfie")),
            ready = json.optBoolean("ready"),
            workMode = json.optString("work_mode").takeIf { it.isNotBlank() },
            workModeLabel = json.optString("work_mode_label").takeIf { it.isNotBlank() },
            requiresSiteGeofence = json.optBoolean("geofence", true),
            breakStatus = brk?.let {
                AttendanceBreakStatus(
                    enabled = it.optBoolean("enabled", false),
                    breakOpen = it.optBoolean("break_open", false),
                    breakStarted = it.optBoolean("break_started", false),
                    breakEnded = it.optBoolean("break_ended", false),
                    breakType = it.optString("break_type").takeIf { s -> s.isNotBlank() && s != "null" },
                    name = it.optString("name").takeIf { s -> s.isNotBlank() && s != "null" },
                    minMinutes = if (it.has("min_minutes") && !it.isNull("min_minutes")) it.optInt("min_minutes") else null,
                    maxMinutes = if (it.has("max_minutes") && !it.isNull("max_minutes")) it.optInt("max_minutes") else null,
                    startTime = it.optString("start_time").takeIf { s -> s.isNotBlank() && s != "null" },
                    endTime = it.optString("end_time").takeIf { s -> s.isNotBlank() && s != "null" },
                )
            } ?: AttendanceBreakStatus(),
            overtimePolicy = ot?.let {
                AttendanceOvertimePolicy(
                    allowPostCheckoutApproval = it.optBoolean("allow_post_checkout_approval", false),
                    allowPostDutyApproval = it.optBoolean("allow_post_duty_approval", false),
                    allowEmergencyUnscheduledCheckin = it.optBoolean("allow_emergency_unscheduled_checkin", false),
                    dutyShortfallToleranceMinutes = it.optInt("duty_shortfall_tolerance_minutes", 0),
                    dutyMaximumMinutes = it.optInt("duty_maximum_minutes", 0),
                    emergencyCheckinAvailable = it.optBoolean("emergency_checkin_available", false),
                )
            } ?: AttendanceOvertimePolicy(),
        )
    }.getOrNull()
}
