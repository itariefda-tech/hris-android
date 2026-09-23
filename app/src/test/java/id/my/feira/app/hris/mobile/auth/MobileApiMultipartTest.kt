package id.my.feira.app.hris.mobile.auth

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets

class MobileApiMultipartTest {
    @Test
    fun onboardingPhotoUsesParseableBoundaryAndIncludesCredentials() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/v1/mobile/auth/onboarding/photo") { exchange ->
            val contentType = exchange.requestHeaders.getFirst("Content-Type").orEmpty()
            val boundary = contentType.substringAfter("boundary=", "")
            val body = exchange.requestBody.readBytes().toString(StandardCharsets.ISO_8859_1)
            val valid = boundary.matches(Regex("[A-Za-z0-9]+")) &&
                body.contains("name=\"email\"\r\n\r\nemployee@example.test") &&
                body.contains("name=\"password\"\r\n\r\ntemporary-password") &&
                body.contains("name=\"photo\"; filename=\"selfie.jpg\"")
            val response = if (valid) {
                "{\"ok\":true,\"data\":{}}"
            } else {
                "{\"ok\":false,\"code\":\"VALIDATION_FAILED\",\"message\":\"multipart invalid\"}"
            }.toByteArray(StandardCharsets.UTF_8)
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(if (valid) 200 else 422, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
        }
        server.start()
        try {
            val api = HttpMobileApi("http://127.0.0.1:${server.address.port}")
            val result = api.submitOnboardingPhoto(
                email = "employee@example.test",
                tempPassword = "temporary-password",
                photoBytes = byteArrayOf(1, 2, 3),
            )
            assertTrue(result is MobileResult.Success)
        } finally {
            server.stop(0)
        }
    }
}
