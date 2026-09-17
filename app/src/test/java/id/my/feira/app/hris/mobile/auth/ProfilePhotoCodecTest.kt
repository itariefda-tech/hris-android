package id.my.feira.app.hris.mobile.auth

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.Base64
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ProfilePhotoCodecTest {
    @Test fun absentPhotoHasNoImage() {
        assertNull((ProfilePhotoCodec.decode(JSONObject().put("available", false)) as MobileResult.Success).value)
    }

    @Test fun acceptsBoundedJpegPayload() {
        val bytes = byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte(), 0xd9.toByte())
        val data = payload(Base64.getEncoder().encodeToString(bytes))
        assertArrayEquals(bytes, (ProfilePhotoCodec.decode(data) as MobileResult.Success).value)
    }

    @Test fun rejectsMalformedAndOversizedImages() {
        val invalid = listOf(JSONObject(), payload("not-base64!"), payload("A".repeat(174765)),
            payload("YWJj"), payload("/9j/2Q==").put("mime_type", "image/svg+xml"),
            payload("/9j/2Q==").put("available", "true"))
        invalid.forEach { assertTrue(ProfilePhotoCodec.decode(it) is MobileResult.Failure) }
    }

    @Test fun photoHttpAdapterUsesFixedPrivateRouteAndRejectsRedirects() {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val redirected = AtomicInteger()
        val requests = AtomicInteger()
        server.createContext("/api/v1/mobile/me/profile-photo") { exchange ->
            assertEquals("GET", exchange.requestMethod)
            assertEquals("Bearer test-access", exchange.requestHeaders.getFirst("Authorization"))
            assertEquals("test-session", exchange.requestHeaders.getFirst("X-Mobile-Device-Session-ID"))
            val index = requests.getAndIncrement()
            if (index == 0) {
                val body = """{"ok":true,"data":{"available":false}}""".toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            } else if (index == 1) {
                exchange.responseHeaders.add("Location", "/unexpected")
                exchange.sendResponseHeaders(302, -1)
                exchange.close()
            } else {
                val body = " ".repeat(200_001).toByteArray()
                exchange.sendResponseHeaders(200, body.size.toLong())
                exchange.responseBody.use { it.write(body) }
            }
        }
        server.createContext("/unexpected") { exchange ->
            redirected.incrementAndGet()
            exchange.sendResponseHeaders(500, -1)
            exchange.close()
        }
        server.start()
        try {
            val api = HttpMobileApi("http://127.0.0.1:${server.address.port}")
            assertTrue(api.getProfilePhoto("test-access", "test-session") is MobileResult.Success)
            assertTrue(api.getProfilePhoto("test-access", "test-session") is MobileResult.Failure)
            assertEquals(0, redirected.get())
            assertTrue(api.getProfilePhoto("test-access", "test-session") is MobileResult.Failure)
        } finally { server.stop(0) }
    }

    private fun payload(value: String) = JSONObject().put("available", true)
        .put("mime_type", "image/jpeg").put("image_base64", value)
}
