package id.my.feira.app.hris.mobile.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class RefreshGateTest {
    @Test
    fun concurrentCallersRotateOnlyOnce() {
        val gate = RefreshGate<MobileTokenPair> { it.accessToken }
        val session = AtomicReference(pair("ma_original"))
        val refreshes = AtomicInteger(0)
        val ready = CountDownLatch(8)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(8)
        val futures = (1..8).map {
            pool.submit<MobileTokenPair> {
                ready.countDown()
                start.await()
                gate.refreshIfUnchanged("ma_original", session::get) {
                    refreshes.incrementAndGet()
                    pair("ma_rotated").also(session::set)
                }
            }
        }
        ready.await()
        start.countDown()
        futures.forEach { assertEquals("ma_rotated", it.get().accessToken) }
        assertEquals(1, refreshes.get())
        pool.shutdownNow()
    }

    @Test
    fun revokedRefreshFailsClosedAndClearsAllLocalSessionMaterial() {
        val credentials = FakeCredentials(pair(""))
        val cache = FakeBootstrapCache(snapshot())
        val api = object : MobileApi {
            override fun login(email: String, password: String, installationId: String) = error("not used")
            override fun refresh(credential: MobileTokenPair): MobileResult<MobileTokenPair> =
                MobileResult.Failure(MobileApiError("REFRESH_TOKEN_REUSE", "Sesi dicabut.", false))
            override fun logout(credential: MobileTokenPair) = MobileResult.Success(Unit)
            override fun bootstrap(accessToken: String, deviceSessionId: String) = error("must not bootstrap after revoke")
        }
        val repository = AuthRepository(api, FakeInstallation(), credentials, cache)

        val result = repository.resume()

        assertTrue(result is MobileResult.Failure)
        assertNull(credentials.load())
        assertNull(cache.load())
    }

    @Test
    fun photoAuthorizationRefreshesExpiredAccessAndRejectsAnotherAccount() {
        val refreshes = AtomicInteger()
        val photoCalls = AtomicInteger()
        val api = object : MobileApi {
            override fun login(email: String, password: String, installationId: String) = MobileResult.Success(pair("ma_original"))
            override fun refresh(credential: MobileTokenPair): MobileResult<MobileTokenPair> {
                refreshes.incrementAndGet()
                return MobileResult.Success(pair("ma_rotated"))
            }
            override fun logout(credential: MobileTokenPair) = MobileResult.Success(Unit)
            override fun bootstrap(accessToken: String, deviceSessionId: String) = MobileResult.Success(snapshot())
            override fun getProfilePhoto(accessToken: String, deviceSessionId: String): MobileResult<ByteArray?> {
                photoCalls.incrementAndGet()
                return if (accessToken == "ma_original") MobileResult.Failure(
                    MobileApiError("INVALID_ACCESS_TOKEN", "Expired", false),
                ) else MobileResult.Success(byteArrayOf(1, 2, 3))
            }
        }
        val repository = AuthRepository(api, FakeInstallation(), FakeCredentials(null), FakeBootstrapCache(null))
        repository.signIn("synthetic@test.local", "synthetic")
        val rejected = repository.authorized("usr_other") { api.getProfilePhoto(it.accessToken, it.deviceSessionId) }
        assertTrue(rejected is MobileResult.Failure)
        assertEquals(0, photoCalls.get())
        val accepted = repository.authorized("usr_test") { api.getProfilePhoto(it.accessToken, it.deviceSessionId) }
        assertTrue(accepted is MobileResult.Success)
        assertEquals(1, refreshes.get())
        assertEquals(2, photoCalls.get())
        repository.logout()
        assertTrue(repository.authorized("usr_test") { api.getProfilePhoto(it.accessToken, it.deviceSessionId) } is MobileResult.Failure)
        assertEquals(2, photoCalls.get())
    }

    private fun pair(access: String) = MobileTokenPair(access, "mr_placeholder", "", "", "", "ms_placeholder")

    private fun snapshot() = BootstrapSnapshot(
        displayName = "Test User",
        accountReference = "usr_test",
        roles = emptyList(),
        compatibilityStatus = "SUPPORTED",
        compatibilityMessage = "",
        capabilities = emptyMap(),
        rawJson = "{}",
    )

    private class FakeInstallation : InstallationIdentity {
        override fun id() = "11111111-1111-1111-1111-111111111111"
    }

    private class FakeCredentials(private var value: MobileTokenPair?) : SessionCredentialStore {
        override fun save(pair: MobileTokenPair) { value = pair }
        override fun load() = value
        override fun clear() { value = null }
    }

    private class FakeBootstrapCache(private var value: BootstrapSnapshot?) : BootstrapCache {
        override fun save(snapshot: BootstrapSnapshot) { value = snapshot }
        override fun load() = value
        override fun clear() { value = null }
    }
}
