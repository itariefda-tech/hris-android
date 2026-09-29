package id.my.feira.app.hris.mobile.auth

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.*
import org.junit.Test
import java.net.InetSocketAddress

class EmployeeRequestHistoryTest {
    @Test fun parsesCanonicalKindsDirectionsTimesAndStatusWithoutChangingLegacyFields() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/mobile/") { exchange ->
            val data = if (exchange.requestURI.path.endsWith("/regularizations")) {
                """{"items":[{"id":1,"work_date":"2026-09-29","correction_type":"update_event","regularization_type":"update_checkout","time":"17:00","status":"CANCELLED"}]}"""
            } else {
                """{"items":[{"id":2,"date_from":"2026-09-29","date_to":"2026-09-30","leave_type":"izin","request_kind":"annual_leave","status":"approved"}]}"""
            }
            val response = """{"ok":true,"data":$data}""".toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        try {
            val api = HttpMobileApi("http://127.0.0.1:${server.address.port}")
            val reg = (api.getRegularizations("test-token", "test-session", 0) as MobileResult.Success).value.single()
            assertEquals("update_event", reg.correctionType)
            assertEquals("update_checkout", reg.regularizationType)
            assertEquals("17:00", reg.time)
            assertEquals("CANCELLED", reg.status)
            val leave = (api.getLeaveRequests("test-token", "test-session", 0) as MobileResult.Success).value.single()
            assertEquals("izin", leave.leaveType)
            assertEquals("annual_leave", leave.requestKind)
            assertEquals("approved", leave.status)
        } finally { server.stop(0) }
    }
}
