package id.my.feira.app.hris.mobile.auth

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class AuthPresenterOnboardingTest {

    @Test
    fun signInTriggersOnboardingGateWhenStatusIsPending() {
        val onboardingJson = JSONObject().apply {
            put("onboarding", JSONObject().apply {
                put("user_id", 81005)
                put("email", "budi@test.local")
                put("name", "Budi Santoso")
                put("photo_complete", false)
                put("password_complete", false)
                put("credential_expires_at", "2026-09-24T12:00:00Z")
            })
        }

        val api = object : MobileApi {
            override fun login(email: String, password: String, installationId: String): MobileResult<MobileTokenPair> =
                MobileResult.Failure(
                    MobileApiError(
                        code = "ONBOARDING_REQUIRED",
                        message = "Aktivasi foto dan kata sandi baru diperlukan.",
                        retryable = false,
                        extra = onboardingJson,
                    )
                )

            override fun refresh(credential: MobileTokenPair) = error("not used")
            override fun logout(credential: MobileTokenPair) = MobileResult.Success(Unit)
            override fun bootstrap(accessToken: String, deviceSessionId: String) = error("not used")
        }

        val repository = AuthRepository(api, FakeInstallation(), FakeCredentials(null), FakeBootstrapCache(null))
        val published = mutableListOf<AuthState>()
        val latch = CountDownLatch(1)
        val presenter = AuthPresenter(
            repository = repository,
            publish = { state ->
                published.add(state)
                if (state is AuthState.OnboardingGate) latch.countDown()
            },
        )

        presenter.signIn("budi@test.local", "GMI-7a9X")
        assertTrue(latch.await(3, TimeUnit.SECONDS))

        val gate = published.last() as AuthState.OnboardingGate
        assertEquals("budi@test.local", gate.pending.email)
        assertEquals("Budi Santoso", gate.pending.name)
        assertFalse(gate.pending.photoComplete)
        assertFalse(gate.pending.passwordComplete)
        assertEquals("GMI-7a9X", gate.pending.currentPassword)
        presenter.close()
    }

    @Test
    fun submitOnboardingPhotoUpdatesGateStateToComplete() {
        val api = object : MobileApi {
            override fun login(email: String, password: String, installationId: String) = error("not used")
            override fun refresh(credential: MobileTokenPair) = error("not used")
            override fun logout(credential: MobileTokenPair) = MobileResult.Success(Unit)
            override fun bootstrap(accessToken: String, deviceSessionId: String) = error("not used")
            override fun submitOnboardingPhoto(email: String, tempPassword: String, photoBytes: ByteArray) =
                MobileResult.Success(Unit)
        }

        val repository = AuthRepository(api, FakeInstallation(), FakeCredentials(null), FakeBootstrapCache(null))
        val published = mutableListOf<AuthState>()
        val latch = CountDownLatch(1)
        val presenter = AuthPresenter(
            repository = repository,
            publish = { state ->
                published.add(state)
                if (state is AuthState.OnboardingGate && state.pending.photoComplete) latch.countDown()
            },
        )

        val initialPending = OnboardingPendingData(
            email = "budi@test.local",
            name = "Budi Santoso",
            photoComplete = false,
            passwordComplete = false,
            credentialExpiresAt = null,
            currentPassword = "GMI-7a9X",
        )

        presenter.submitOnboardingPhoto(initialPending, byteArrayOf(1, 2, 3)) { success, _ ->
            assertTrue(success)
        }
        assertTrue(latch.await(3, TimeUnit.SECONDS))

        val gate = published.last() as AuthState.OnboardingGate
        assertTrue(gate.pending.photoComplete)
        presenter.close()
    }

    @Test
    fun submitOnboardingPasswordTransitionsToReadyState() {
        val tokenPair = MobileTokenPair("ma_token", "mr_token", "", "", "", "ms_token")
        val api = object : MobileApi {
            override fun login(email: String, password: String, installationId: String) = error("not used")
            override fun refresh(credential: MobileTokenPair) = error("not used")
            override fun logout(credential: MobileTokenPair) = MobileResult.Success(Unit)
            override fun bootstrap(accessToken: String, deviceSessionId: String) = MobileResult.Success(snapshot())
            override fun submitOnboardingPassword(
                email: String,
                currentPassword: String,
                newPassword: String,
                newPassword2: String,
                installationId: String
            ): MobileResult<MobileTokenPair> = MobileResult.Success(tokenPair)
        }

        val repository = AuthRepository(api, FakeInstallation(), FakeCredentials(null), FakeBootstrapCache(null))
        val published = mutableListOf<AuthState>()
        val latch = CountDownLatch(1)
        val presenter = AuthPresenter(
            repository = repository,
            publish = { state ->
                published.add(state)
                if (state is AuthState.Ready) latch.countDown()
            },
        )

        val pending = OnboardingPendingData(
            email = "budi@test.local",
            name = "Budi Santoso",
            photoComplete = true,
            passwordComplete = false,
            credentialExpiresAt = null,
            currentPassword = "GMI-7a9X",
        )

        presenter.submitOnboardingPassword(pending, "NewPassword123!", "NewPassword123!") { success, _ ->
            assertTrue(success)
        }
        assertTrue(latch.await(3, TimeUnit.SECONDS))

        val ready = published.last() as AuthState.Ready
        assertEquals("Budi Santoso", ready.bootstrap.displayName)
        presenter.close()
    }

    @Test
    fun selfRegisterAndRecoveryNavigationTransitions() {
        val repository = AuthRepository(
            object : MobileApi {
                override fun login(email: String, password: String, installationId: String) = error("not used")
                override fun refresh(credential: MobileTokenPair) = error("not used")
                override fun logout(credential: MobileTokenPair) = MobileResult.Success(Unit)
                override fun bootstrap(accessToken: String, deviceSessionId: String) = error("not used")
            },
            FakeInstallation(),
            FakeCredentials(null),
            FakeBootstrapCache(null),
        )

        val published = mutableListOf<AuthState>()
        val presenter = AuthPresenter(repository = repository, publish = { published.add(it) })

        presenter.showSelfRegister()
        assertEquals(AuthState.SelfRegister, published.last())

        presenter.showPasswordRecovery()
        assertEquals(AuthState.PasswordRecovery, published.last())

        presenter.backToLogin()
        assertEquals(AuthState.SignedOut, published.last())

        presenter.close()
    }

    private fun snapshot() = BootstrapSnapshot(
        displayName = "Budi Santoso",
        accountReference = "usr_budi",
        roles = listOf("employee"),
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
