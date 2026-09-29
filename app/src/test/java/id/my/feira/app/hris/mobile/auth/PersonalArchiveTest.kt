package id.my.feira.app.hris.mobile.auth

import com.sun.net.httpserver.HttpServer
import id.my.feira.app.hris.mobile.attendance.profileArchiveCollapsedCount
import id.my.feira.app.hris.mobile.attendance.profileArchiveFields
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress

class PersonalArchiveTest {
    @Test fun personalArchiveParsesAvailableProfileAndAssignmentFields() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/mobile/") { exchange ->
            val response = """{
              "ok": true,
              "data": {
                "profile": {"name":"UAT Employee","email":"uat@test.local","site":"Site A","client":"Client A","job_title":"Officer","duty_status":"ON DUTY"},
                "employee": {"nik":"EMP-001","no_hp":"08123","address":"Jalan Pengujian Nomor 123, Jakarta","gender":"male","status_nikah":"married","notes":"Synthetic UAT profile"},
                "assignment": {"shift":"Shift Pagi","post":"Lobby Utama"},
                "archive": {"verified":2,"pending":1,"items":[]}
              }
            }""".trimIndent().toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        try {
            val api = HttpMobileApi("http://127.0.0.1:${server.address.port}")
            val payload = (api.getPersonalArchive("test-token", "test-session") as MobileResult.Success).value
            val fields = payload.profileArchiveFields()

            assertEquals("uat@test.local", payload.email)
            assertEquals("Client A", payload.client)
            assertEquals("Lobby Utama", payload.post)
            assertEquals("Male", fields.first { it.label == "Jenis Kelamin" }.value)
            assertEquals("Jalan Pengujian Nomor 123, Jakarta", fields.first { it.label == "Address" }.value)
            assertEquals(13, fields.size)
            assertEquals(8, profileArchiveCollapsedCount(fields.size))
            assertTrue(fields.take(profileArchiveCollapsedCount(fields.size)).any { it.label == "Address" })
        } finally {
            server.stop(0)
        }
    }

    @Test fun collapsedProfileAlwaysUsesBoundedSixtyPercentWindow() {
        assertEquals(0, profileArchiveCollapsedCount(0))
        assertEquals(1, profileArchiveCollapsedCount(1))
        assertEquals(2, profileArchiveCollapsedCount(3))
        assertEquals(6, profileArchiveCollapsedCount(10))
    }
}
