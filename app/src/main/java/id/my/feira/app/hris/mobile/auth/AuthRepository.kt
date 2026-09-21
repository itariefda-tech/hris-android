package id.my.feira.app.hris.mobile.auth

class AuthRepository(
    private val api: MobileApi,
    private val installationIdentityStore: InstallationIdentity,
    private val secureSessionStore: SessionCredentialStore,
    private val bootstrapCache: BootstrapCache,
) {
    @Volatile private var inMemorySession: MobileTokenPair? = null
    private val refreshGate = RefreshGate<MobileTokenPair> { it.accessToken }

    fun cachedBootstrap(): BootstrapSnapshot? = bootstrapCache.load()

    fun activeSession(): MobileTokenPair? = inMemorySession

    @Synchronized fun resume(): MobileResult<BootstrapSnapshot> {
        val stored = secureSessionStore.load() ?: return MobileResult.Failure(sessionRequired())
        return serializedRefresh(observedAccessToken = "", fallback = stored).flatMap(::loadBootstrap)
    }

    @Synchronized fun signIn(email: String, password: String): MobileResult<BootstrapSnapshot> =
        api.login(email, password, installationIdentityStore.id()).flatMap { pair ->
            persist(pair)
            loadBootstrap(pair)
        }

    fun submitOnboardingPhoto(
        email: String,
        tempPassword: String,
        photoBytes: ByteArray,
    ): MobileResult<Unit> = api.submitOnboardingPhoto(email, tempPassword, photoBytes)

    @Synchronized
    fun submitOnboardingPassword(
        email: String,
        currentPassword: String,
        newPassword: String,
        newPassword2: String,
    ): MobileResult<BootstrapSnapshot> =
        api.submitOnboardingPassword(
            email = email,
            currentPassword = currentPassword,
            newPassword = newPassword,
            newPassword2 = newPassword2,
            installationId = installationIdentityStore.id(),
        ).flatMap { pair ->
            persist(pair)
            loadBootstrap(pair)
        }

    @Synchronized
    fun signup(request: SignupRequest): MobileResult<BootstrapSnapshot> =
        api.signup(request, installationIdentityStore.id()).flatMap { pair ->
            persist(pair)
            loadBootstrap(pair)
        }

    fun forgotPassword(
        identifier: String,
        loginType: String = "email",
        method: String = "email_link",
    ): MobileResult<String> = api.forgotPassword(identifier, loginType, method)

    fun resetPassword(
        token: String,
        newPassword: String,
        newPassword2: String,
    ): MobileResult<String> = api.resetPassword(token, newPassword, newPassword2)

    @Synchronized fun logout(): MobileResult<Unit> {
        val session = inMemorySession ?: secureSessionStore.load()
        val result = session?.let(api::logout) ?: MobileResult.Success(Unit)
        // Local credential material is always removed, including a network failure.
        clearLocal()
        return result
    }

    fun withRefreshedSession(observedAccessToken: String): MobileResult<MobileTokenPair> {
        val active = inMemorySession ?: return MobileResult.Failure(sessionRequired())
        return serializedRefresh(observedAccessToken, active)
    }

    /** Serialize foreground/background auth and hold the account boundary through each call. */
    @Synchronized fun <T> authorized(account: String, call: (MobileTokenPair) -> MobileResult<T>): MobileResult<T> {
        if (cachedBootstrap()?.accountReference != account) return MobileResult.Failure(sessionRequired())
        if (inMemorySession == null) {
            val resumed = resume()
            if (resumed is MobileResult.Failure) return resumed
        }
        if (cachedBootstrap()?.accountReference != account) return MobileResult.Failure(sessionRequired())
        val session = inMemorySession ?: return MobileResult.Failure(sessionRequired())
        val first = call(session)
        if (first is MobileResult.Failure && first.error.code in setOf("INVALID_ACCESS_TOKEN", "AUTHENTICATION_REQUIRED")) {
            return serializedRefresh(session.accessToken, session).flatMap { call(it) }
        }
        return first
    }

    private fun refresh(credential: MobileTokenPair): MobileResult<MobileTokenPair> = api.refresh(credential).also { result ->
        when (result) {
            is MobileResult.Success -> persist(result.value)
            is MobileResult.Failure -> if (!result.error.retryable) clearLocal()
        }
    }

    private fun loadBootstrap(pair: MobileTokenPair): MobileResult<BootstrapSnapshot> {
        val first = api.bootstrap(pair.accessToken, pair.deviceSessionId)
        val result = if (first is MobileResult.Failure && first.error.code in setOf("INVALID_ACCESS_TOKEN", "AUTHENTICATION_REQUIRED")) {
            serializedRefresh(pair.accessToken, pair).flatMap { refreshed ->
                api.bootstrap(refreshed.accessToken, refreshed.deviceSessionId)
            }
        } else first
        return result.also { response ->
            when (response) {
                is MobileResult.Success -> bootstrapCache.save(response.value)
                is MobileResult.Failure -> if (!response.error.retryable) clearLocal()
            }
        }
    }

    private fun persist(pair: MobileTokenPair) {
        inMemorySession = pair
        secureSessionStore.save(pair)
    }

    private fun clearLocal() {
        inMemorySession = null
        secureSessionStore.clear()
        bootstrapCache.clear()
    }

    private fun sessionRequired() = MobileApiError("SESSION_REQUIRED", "Silakan login kembali.", false)

    private fun serializedRefresh(observedAccessToken: String, fallback: MobileTokenPair): MobileResult<MobileTokenPair> = try {
        MobileResult.Success(
            refreshGate.refreshIfUnchanged(
                observedAccessToken = observedAccessToken,
                current = { inMemorySession ?: fallback },
            ) {
                when (val result = refresh(inMemorySession ?: fallback)) {
                    is MobileResult.Success -> result.value
                    is MobileResult.Failure -> throw RefreshFailed(result.error)
                }
            },
        )
    } catch (failure: RefreshFailed) {
        MobileResult.Failure(failure.error)
    }

    private class RefreshFailed(val error: MobileApiError) : RuntimeException()
}
