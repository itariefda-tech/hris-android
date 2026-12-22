package id.my.feira.app.hris.mobile.attendance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceTodayCodecTest {
    @Test
    fun encodesAndDecodesBreakAndOvertimePolicy() {
        val original = AttendanceTodayContext(
            date = "2026-12-22",
            dutyStatus = DutyStatus.OFF_DUTY,
            checkinTime = null,
            checkoutTime = null,
            site = AttendanceSite(10L, "Site Monas", -6.175392, 106.827153, 500.0),
            shift = AttendanceShift("Shift Pagi", "08:00", "17:00"),
            policy = AttendancePolicy(allowGps = true, allowQr = true, requireSelfie = false),
            ready = false,
            breakStatus = AttendanceBreakStatus(
                enabled = true,
                breakOpen = false,
                breakStarted = true,
                breakEnded = true,
                breakType = "event_based",
                name = "Istirahat Shift",
                minMinutes = 15,
                maxMinutes = 60,
                startTime = "12:00",
                endTime = "12:45",
            ),
            overtimePolicy = AttendanceOvertimePolicy(
                allowPostCheckoutApproval = true,
                allowPostDutyApproval = true,
                allowEmergencyUnscheduledCheckin = true,
                dutyShortfallToleranceMinutes = 90,
                dutyMaximumMinutes = 720,
                emergencyCheckinAvailable = true,
            ),
        )

        val encoded = AttendanceTodayCodec.encode(original)
        val decoded = AttendanceTodayCodec.decode(encoded)

        assertNotNull(decoded)
        assertTrue(decoded!!.breakStatus.enabled)
        assertTrue(decoded.breakStatus.breakStarted)
        assertTrue(decoded.breakStatus.breakEnded)
        assertEquals("event_based", decoded.breakStatus.breakType)
        assertEquals("Istirahat Shift", decoded.breakStatus.name)
        assertEquals(15, decoded.breakStatus.minMinutes)
        assertEquals(60, decoded.breakStatus.maxMinutes)
        assertEquals("12:00", decoded.breakStatus.startTime)
        assertEquals("12:45", decoded.breakStatus.endTime)
        assertTrue(decoded.overtimePolicy.allowPostCheckoutApproval)
        assertTrue(decoded.overtimePolicy.allowPostDutyApproval)
        assertTrue(decoded.overtimePolicy.allowEmergencyUnscheduledCheckin)
        assertEquals(90, decoded.overtimePolicy.dutyShortfallToleranceMinutes)
        assertEquals(720, decoded.overtimePolicy.dutyMaximumMinutes)
        assertTrue(decoded.overtimePolicy.emergencyCheckinAvailable)
    }
}
