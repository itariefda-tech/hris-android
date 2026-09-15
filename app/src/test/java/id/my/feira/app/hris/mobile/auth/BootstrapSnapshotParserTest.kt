package id.my.feira.app.hris.mobile.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertFalse(snapshot?.capabilities?.get("leave")?.enabled == true)
        assertEquals("NOT_RELEASED_IN_A1", snapshot?.capabilities?.get("leave")?.reason)
    }
}
