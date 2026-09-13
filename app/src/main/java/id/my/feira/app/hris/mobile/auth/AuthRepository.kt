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

    fun resume(): MobileResult<BootstrapSnapshot> {
        val stored = secureSessionStore.load() ?: return MobileResult.Failure(sessionRequired())
        return serializedRefresh(observedAccessToken = "", fallback = stored).flatMap(::loadBootstrap)
    }

    fun signIn(email: String, password: String): MobileResult<BootstrapSnapshot> =
        api.login(email, password, installationIdentityStore.id()).flatMap { pair ->
            persist(pair)
            loadBootstrap(pair)
        }

    fun logout(): MobileResult<Unit> {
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
