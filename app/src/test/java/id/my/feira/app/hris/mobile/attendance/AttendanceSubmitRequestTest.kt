package id.my.feira.app.hris.mobile.attendance

import org.junit.Assert.assertEquals
import org.junit.Test

class AttendanceSubmitRequestTest {
    @Test
    fun qrRequestKeepsMethodAndQrData() {
        val request = AttendanceSubmitRequest(
            clientEventId = "550e8400-e29b-41d4-a716-446655440000",
            method = "qr",
            qrData = "demo|1710000000|nonce|IN|1|sig",
        )

        val payload = request.asPayloadMap()

        assertEquals("qr", payload["method"])
        assertEquals("demo|1710000000|nonce|IN|1|sig", payload["qr_data"])
        assertEquals(false, payload.containsKey("emergency_duty"))
    }

    @Test
    fun emergencyDutyAddsFlagToPayload() {
        val request = AttendanceSubmitRequest(
            clientEventId = "550e8400-e29b-41d4-a716-446655440001",
            method = "gps",
            lat = -6.175392,
            lon = 106.827153,
            emergencyDuty = true,
        )

        val payload = request.asPayloadMap()

        assertEquals(true, payload["emergency_duty"])
    }
}
