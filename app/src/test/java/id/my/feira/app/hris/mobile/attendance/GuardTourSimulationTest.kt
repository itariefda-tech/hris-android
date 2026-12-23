package id.my.feira.app.hris.mobile.attendance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardTourSimulationTest {

    @Test
    fun `defaultDemoSimCheckpoints provides 6 checkpoints centered on CP-04 next`() {
        val nodes = defaultDemoSimCheckpoints()
        assertEquals(6, nodes.size)
        assertEquals("CP-01", nodes[0].shortCode)
        assertEquals("CP-04", nodes[3].shortCode)
        assertEquals("Koridor Mori Tower", nodes[3].name)
        assertEquals("next", nodes[3].status)
        assertEquals("flagged", nodes[2].status)
    }

    @Test
    fun `projectGuardTourCheckpoints normalizes real geo coordinates inside viewport`() {
        val cps = listOf(
            GuardTourCheckpoint(1L, 1, "Pos A", status = "done", radiusMeters = 15, latitude = -6.210, longitude = 106.810),
            GuardTourCheckpoint(2L, 2, "Pos B", status = "next", radiusMeters = 20, latitude = -6.215, longitude = 106.818),
            GuardTourCheckpoint(3L, 3, "Pos C", status = "pending", radiusMeters = 10, latitude = -6.212, longitude = 106.822),
        )
        val projected = projectGuardTourCheckpoints(
            checkpoints = cps,
            siteName = "Menara Uji",
            routeName = "Rute A",
            scanMode = "nfc",
            requireGps = true,
            requireSelfie = true,
            strictMode = true,
        )
        assertEquals(3, projected.size)
        projected.forEach { node ->
            assertTrue(node.normX in 0.12f..0.88f)
            assertTrue(node.normY in 0.16f..0.84f)
            assertEquals("Ya, wajib", node.selfieRequired)
            assertEquals("GPS Wajib", node.bssid)
        }
        assertEquals("NFC UID", projected[0].qrKey)
    }

    @Test
    fun `projectGuardTourCheckpoints falls back to closed loop when coordinates are missing`() {
        val cps = listOf(
            GuardTourCheckpoint(1L, 1, "Titik 1"),
            GuardTourCheckpoint(2L, 2, "Titik 2"),
            GuardTourCheckpoint(3L, 3, "Titik 3"),
            GuardTourCheckpoint(4L, 4, "Titik 4"),
        )
        val projected = projectGuardTourCheckpoints(cps, "Site", "Rute", "qr", false, false, false)
        assertEquals(4, projected.size)
        val distinctCoords = projected.map { "${it.normX},${it.normY}" }.toSet()
        assertEquals(4, distinctCoords.size)
    }

    @Test
    fun `interpolateGuardTourRoute wraps smoothly across closed patrol route`() {
        val nodes = defaultDemoSimCheckpoints()
        val p0 = interpolateGuardTourRoute(nodes, 0f)
        val pMid = interpolateGuardTourRoute(nodes, 50f)
        val p100 = interpolateGuardTourRoute(nodes, 100f)
        assertEquals(nodes[0].normX, p0.x, 0.001f)
        assertEquals(nodes[0].normY, p0.y, 0.001f)
        assertTrue(pMid.segmentIndex in nodes.indices)
        assertTrue(p0.headingDeg.isFinite())
        assertEquals(p0.x, p100.x, 0.001f)
        assertEquals(p0.y, p100.y, 0.001f)
    }

    @Test
    fun `buildGuardTourLeafletHtml includes checkpoints polyline and escapes HTML`() {
        val html = buildGuardTourLeafletHtml(
            checkpoints = listOf(
                GuardTourCheckpoint(1L, 1, "Pos <Script> 'Utama'", status = "done", radiusMeters = 15, latitude = -6.21, longitude = 106.81),
                GuardTourCheckpoint(2L, 2, "Pos Timur", status = "next", radiusMeters = 20, latitude = -6.22, longitude = 106.82),
            ),
            siteLat = -6.215,
            siteLng = 106.815,
            siteName = "Site 'Utama'",
            gpsLat = -6.211,
            gpsLng = 106.811,
            gpsAcc = 12f,
        )
        assertTrue(html.contains("L.polyline"))
        assertTrue(html.contains("&lt;Script&gt;"))
        assertTrue(html.contains("Pos Timur"))
    }
}
