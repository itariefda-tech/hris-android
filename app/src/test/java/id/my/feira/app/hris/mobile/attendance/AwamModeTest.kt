package id.my.feira.app.hris.mobile.attendance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AwamModeTest {

    @Test
    fun `buildAwamDashboardItems produces exactly 10 buttons in 5 rows x 2 cols with required sequence`() {
        val items = buildAwamDashboardItems(isWorking = false, isShiftClosed = false)

        // Exactly 10 buttons
        assertEquals(10, items.size)

        // 5 rows x 2 columns
        val rows = items.chunked(2)
        assertEquals(5, rows.size)
        rows.forEach { row ->
            assertEquals(2, row.size)
        }

        // Row 1: Jadwal and Laporan
        assertEquals("JADWAL", rows[0][0].title)
        assertEquals("LAPORAN", rows[0][1].title)

        // Row 2: Masuk and Pulang
        assertEquals("MASUK", rows[1][0].title)
        assertEquals("PULANG", rows[1][1].title)

        // Row 3: Izin & Cuti and Koreksi
        assertEquals("IZIN & CUTI", rows[2][0].title)
        assertEquals("KOREKSI", rows[2][1].title)

        // Row 4: Slip Gaji and Notifikasi
        assertEquals("SLIP GAJI", rows[3][0].title)
        assertEquals("NOTIFIKASI", rows[3][1].title)

        // Row 5: Data Record and Tutup
        assertEquals("DATA RECORD", rows[4][0].title)
        assertEquals("TUTUP", rows[4][1].title)
        assertTrue(rows[4][1].isExit)
    }

    @Test
    fun `Masuk and Pulang button locking contract transitions based on duty status`() {
        // State 1: Off Duty / Belum Masuk -> Masuk open/enabled, Pulang locked/disabled
        val offDutyItems = buildAwamDashboardItems(isWorking = false, isShiftClosed = false)
        val masukBtnOff = offDutyItems.first { it.sectionName == "masuk" }
        val pulangBtnOff = offDutyItems.first { it.sectionName == "pulang" }
        assertTrue("Masuk must be enabled when off duty", masukBtnOff.enabled)
        assertFalse("Pulang must be locked when off duty", pulangBtnOff.enabled)

        // State 2: On Duty / Sudah Absen Masuk -> Masuk locked/disabled, Pulang open/enabled
        val onDutyItems = buildAwamDashboardItems(isWorking = true, isShiftClosed = false)
        val masukBtnOn = onDutyItems.first { it.sectionName == "masuk" }
        val pulangBtnOn = onDutyItems.first { it.sectionName == "pulang" }
        assertFalse("Masuk must be locked when on duty", masukBtnOn.enabled)
        assertTrue("Pulang must be enabled when on duty", pulangBtnOn.enabled)
        assertTrue(masukBtnOn.subtitle.contains("Lock") || masukBtnOn.subtitle.contains("Terkunci"))

        // State 3: Shift Closed / Sudah Pulang -> Both Masuk and Pulang locked/disabled
        val closedItems = buildAwamDashboardItems(isWorking = false, isShiftClosed = true)
        val masukBtnClosed = closedItems.first { it.sectionName == "masuk" }
        val pulangBtnClosed = closedItems.first { it.sectionName == "pulang" }
        assertFalse("Masuk must be locked when shift closed", masukBtnClosed.enabled)
        assertFalse("Pulang must be locked when shift closed", pulangBtnClosed.enabled)
    }

    @Test
    fun `Header height is strictly 2x button height`() {
        assertEquals(AWAM_HEADER_HEIGHT, AWAM_BUTTON_HEIGHT * 2)
    }
}
