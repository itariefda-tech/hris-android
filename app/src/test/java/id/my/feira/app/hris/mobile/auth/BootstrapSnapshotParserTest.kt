package id.my.feira.app.hris.mobile.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BootstrapSnapshotParserTest {
    @Test
    fun parsesEmployeeCapabilitiesFromBootstrap() {
        val rawJson = """
            {
              "compatibility": {"status": "OK"},
              "identity": {"display_name": "Arief Da", "roles": ["employee"]},
              "authorization": {
                "capabilities": {
                  "attendance": {"enabled": true, "reason": null, "version": 1},
                  "leave": {"enabled": false, "reason": "NOT_RELEASED_IN_A1", "version": 1},
                  "notifications": {"enabled": false, "reason": "NOT_RELEASED_IN_A1", "version": 1}
                }
              }
            }
            """.trimIndent()

        val snapshot = BootstrapSnapshotParser.fromJson(rawJson)

        assertEquals("Arief Da", snapshot?.displayName)
        assertEquals(listOf("employee"), snapshot?.roles)
        assertEquals("OK", snapshot?.compatibilityStatus)
        assertTrue(snapshot?.capabilities?.get("attendance")?.enabled == true)
        assertNull(snapshot?.capabilities?.get("attendance")?.reason)
        assertFalse(snapshot?.capabilities?.get("leave")?.enabled == true)
        assertEquals("NOT_RELEASED_IN_A1", snapshot?.capabilities?.get("leave")?.reason)
    }

    @Test
    fun malformedBootstrapReturnsNull() {
        assertNull(BootstrapSnapshotParser.fromJson("{invalid"))
    }

    @Test
    fun missingCapabilitiesDoNotEnableEmployeeFeatures() {
        val snapshot = BootstrapSnapshotParser.fromJson("""{"identity":{"roles":["employee"]}}""")

        assertEquals(emptyMap<String, CapabilityState>(), snapshot?.capabilities)
    }
}
