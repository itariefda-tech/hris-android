package id.my.feira.app.hris.mobile.attendance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AttendanceContractsTest {

    @Test
    fun testAttendanceTodayContextCreation() {
        val site = AttendanceSite(
            id = 100L,
            name = "Site Monas",
            lat = -6.175392,
            lng = 106.827153,
            radiusMeters = 500.0,
        )
        val shift = AttendanceShift(
            name = "Shift Pagi",
            startTime = "08:00",
            endTime = "17:00",
        )
        val policy = AttendancePolicy(
            allowGps = true,
            allowQr = true,
            requireSelfie = false,
        )
        val context = AttendanceTodayContext(
            date = "2026-09-13",
            dutyStatus = DutyStatus.OFF_DUTY,
            checkinTime = null,
            checkoutTime = null,
            site = site,
            shift = shift,
            policy = policy,
            ready = true,
        )

        assertEquals("2026-09-13", context.date)
        assertEquals(DutyStatus.OFF_DUTY, context.dutyStatus)
        assertEquals("Site Monas", context.site?.name)
        assertEquals(500.0, context.site?.radiusMeters ?: 0.0, 0.001)
        assertEquals("Shift Pagi", context.shift?.name)
        assertTrue(context.policy.allowGps)
        assertFalse(context.policy.requireSelfie)
        assertTrue(context.ready)
    }

    @Test
    fun testAttendanceReceiptCreation() {
        val receipt = AttendanceReceipt(
            receiptId = "rcpt_123456",
            clientEventId = "evt-uuid-001",
            serverEventId = 9988L,
            action = "checkin",
            status = "accepted",
            occurredAt = "2026-09-13T08:00:00Z",
            date = "2026-09-13",
            time = "08:00",
            siteName = "Site Monas",
            message = "Presensi masuk berhasil dicatat.",
        )

        assertEquals("rcpt_123456", receipt.receiptId)
        assertEquals("accepted", receipt.status)
        assertEquals("checkin", receipt.action)
        assertEquals(9988L, receipt.serverEventId)
        assertNotNull(receipt.occurredAt)
    }

    @Test
    fun testAttendanceDutyStatusTransitions() {
        assertEquals("OFF_DUTY", DutyStatus.OFF_DUTY.name)
        assertEquals("ON_DUTY", DutyStatus.ON_DUTY.name)
        assertEquals("SHIFT_CLOSED", DutyStatus.SHIFT_CLOSED.name)
    }
}
