package id.my.feira.app.hris.mobile.auth

import com.sun.net.httpserver.HttpServer
import id.my.feira.app.hris.mobile.attendance.ProfileArchiveRow
import id.my.feira.app.hris.mobile.attendance.buildProfileArchiveRows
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
                "employee": {
                    "nik":"EMP-001","no_hp":"08123","address":"Jalan Pengujian Nomor 123, Jakarta",
                    "gender":"male","status_nikah":"married","notes":"Synthetic UAT profile",
                    "place_of_birth":"Jakarta","date_of_birth":"1995-05-15","religion":"islam","blood_type":"O",
                    "nationality":"Indonesia","ktp_number":"3171012345678901","npwp_number":"12.345.678.9-012.000",
                    "number_of_dependents":2,"first_join_date":"2023-01-10","province":"DKI Jakarta",
                    "city":"Jakarta Selatan","district":"Kebayoran Baru","village":"Senayan","postal_code":"12190",
                    "emergency_contact_name":"Jane Doe","emergency_contact_phone":"081298765432","emergency_contact_relation":"Istri"
                },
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
            assertEquals("Islam", fields.first { it.label == "Agama" }.value)
            assertEquals("Jakarta", fields.first { it.label == "Tempat Lahir" }.value)
            assertEquals("1995-05-15", fields.first { it.label == "Tanggal Lahir" }.value)
            assertEquals("3171012345678901", fields.first { it.label == "No. KTP" }.value)
            assertEquals("Jane Doe (Istri) 081298765432", fields.first { it.label == "Kontak Darurat" }.value)
            assertEquals(28, fields.size)

            val rows = buildProfileArchiveRows(fields)
            assertTrue(rows.isNotEmpty())
            // First row pairs NIK and No HP (both short)
            assertTrue(rows.first() is ProfileArchiveRow.Pair)
            // Email is full width (Single)
            assertTrue(rows.any { it is ProfileArchiveRow.Single && it.field.label == "Email" })
            // Address is full width (Single)
            assertTrue(rows.any { it is ProfileArchiveRow.Single && it.field.label == "Address" })

            assertEquals(5, profileArchiveCollapsedCount(rows.size))
        } finally {
            server.stop(0)
        }
    }

    @Test fun collapsedProfileAlwaysUsesBoundedFiveRowsWindow() {
        assertEquals(0, profileArchiveCollapsedCount(0))
        assertEquals(1, profileArchiveCollapsedCount(1))
        assertEquals(3, profileArchiveCollapsedCount(3))
        assertEquals(5, profileArchiveCollapsedCount(5))
        assertEquals(5, profileArchiveCollapsedCount(10))
    }
}
