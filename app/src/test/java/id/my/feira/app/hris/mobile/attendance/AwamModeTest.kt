package id.my.feira.app.hris.mobile.attendance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AwamModeTest {

    @Test
    fun `buildAwamDashboardItems produces exactly 11 buttons with 10 in 5 rows x 2 cols and 1 full width mode standard button`() {
        val items = buildAwamDashboardItems(isWorking = false)

        // Exactly 11 buttons total
        assertEquals(11, items.size)

        // 10 grid items in 5 rows x 2 columns
        val gridItems = items.take(10)
        val rows = gridItems.chunked(2)
        assertEquals(5, rows.size)
        rows.forEach { row ->
            assertEquals(2, row.size)
        }

        // Row 1: Jadwal and Laporan
        assertEquals("JADWAL", rows[0][0].title)
        assertEquals("LAPORAN", rows[0][1].title)
        assertFalse(rows[0][0].isPrimary)
        assertFalse(rows[0][1].isPrimary)

        // Row 2: Masuk and Pulang (Primary actions +50% height)
        assertEquals("MASUK", rows[1][0].title)
        assertEquals("PULANG", rows[1][1].title)
        assertTrue("Masuk must be primary", rows[1][0].isPrimary)
        assertTrue("Pulang must be primary", rows[1][1].isPrimary)

        // Row 3: Izin & Cuti and Koreksi
        assertEquals("IZIN & CUTI", rows[2][0].title)
        assertEquals("KOREKSI", rows[2][1].title)

        // Row 4: Slip Gaji and Notifikasi
        assertEquals("SLIP GAJI", rows[3][0].title)
        assertEquals("NOTIFIKASI", rows[3][1].title)

        // Row 5: Data Record and Tukar Jaga
        assertEquals("DATA RECORD", rows[4][0].title)
        assertEquals("TUKAR TUGAS", rows[4][1].title)
        assertEquals("tukar jaga", rows[4][1].sectionName)

        // Button 11: Mode Standard (Full width 2-column fit window horizontal)
        val exitItem = items[10]
        assertEquals("Exit to mode Standard", exitItem.title)
        assertEquals("mode standard", exitItem.sectionName)
        assertTrue(exitItem.isExit)
        assertTrue(exitItem.enabled)
        assertFalse(exitItem.isPrimary)
    }

    @Test
    fun `Masuk and Pulang button locking contract transitions based on duty status`() {
        // State 1: Off Duty / Belum Masuk -> Masuk open/enabled, Pulang locked/disabled
        val offDutyItems = buildAwamDashboardItems(isWorking = false)
        val masukBtnOff = offDutyItems.first { it.sectionName == "masuk" }
        val pulangBtnOff = offDutyItems.first { it.sectionName == "pulang" }
        assertTrue("Masuk must be enabled when off duty", masukBtnOff.enabled)
        assertFalse("Pulang must be locked when off duty", pulangBtnOff.enabled)
        assertTrue("Masuk is primary", masukBtnOff.isPrimary)
        assertTrue("Pulang is primary", pulangBtnOff.isPrimary)

        // State 2: On Duty / Sudah Absen Masuk -> Masuk locked/disabled, Pulang open/enabled
        val onDutyItems = buildAwamDashboardItems(isWorking = true)
        val masukBtnOn = onDutyItems.first { it.sectionName == "masuk" }
        val pulangBtnOn = onDutyItems.first { it.sectionName == "pulang" }
        assertFalse("Masuk must be locked when on duty", masukBtnOn.enabled)
        assertTrue("Pulang must be enabled when on duty", pulangBtnOn.enabled)
        assertTrue(masukBtnOn.subtitle.contains("Lock") || masukBtnOn.subtitle.contains("Terkunci") || masukBtnOn.subtitle.contains("Sudah"))
    }

    @Test
    fun `getAwamConfig supports mode standard and aliases`() {
        val std = getAwamConfig("mode standard")
        assertEquals("Exit to mode Standard", std.title)
        assertEquals("mode standard", std.sectionName)
        assertTrue(std.isExit)

        val tutupAlias = getAwamConfig("tutup")
        assertEquals("Exit to mode Standard", tutupAlias.title)

        val swap = getAwamConfig("tukar jaga")
        assertEquals("TUKAR TUGAS", swap.title)
        assertEquals("tukar jaga", swap.sectionName)

        val team = getAwamConfig("persetujuan tim")
        assertEquals("PERSETUJUAN TIM", team.title)
        assertEquals("persetujuan tim", team.sectionName)

        val lembur = getAwamConfig("lembur")
        assertEquals("LEMBUR", lembur.title)
        assertEquals("lembur", lembur.sectionName)
        assertFalse(isMockPage("lembur"))

        val guardTour = getAwamConfig("guard tour")
        assertEquals("GUARD TOUR", guardTour.title)
        assertFalse(isMockPage("guard tour"))

        val patrolOps = getAwamConfig("patroli ops")
        assertEquals("PATROLI OPS", patrolOps.title)
        assertFalse(isMockPage("patroli ops"))

        val comm = getAwamConfig("komunikasi")
        assertEquals("KOMUNIKASI", comm.title)
        assertFalse(isMockPage("komunikasi"))
    }

    @Test
    fun `data record is not a mock page and maps to canonical page`() {
        assertFalse(isMockPage("data record"))
        assertFalse(isMockPage("Data record"))
        assertFalse(isMockPage("profile"))
        assertFalse(isMockPage("logistik"))
        assertFalse(isMockPage("logistik & registrasi"))
    }

    @Test
    fun `Header height is strictly 2x button height`() {
        assertEquals(AWAM_HEADER_HEIGHT, AWAM_BUTTON_HEIGHT * 2)
    }
}
