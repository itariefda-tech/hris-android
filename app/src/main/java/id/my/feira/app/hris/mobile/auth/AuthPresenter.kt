package id.my.feira.app.hris.mobile.auth

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class AuthPresenter(
    private val repository: AuthRepository,
    private val publish: (AuthState) -> Unit,
    private val executor: ExecutorService = Executors.newSingleThreadExecutor(),
) {
    fun start(isConfigured: Boolean) {
        if (!isConfigured) {
            publish(AuthState.ConfigRequired("URL debug belum dikonfigurasi atau bukan http(s) valid untuk perangkat lokal."))
            return
        }
        val cached = repository.cachedBootstrap()
        cached?.let { publish(it.toReadyState(stale = true)) }
        executor.execute {
            if (cached == null) publish(AuthState.Loading)
            val resumed = repository.resume()
            if (resumed is MobileResult.Failure && resumed.error.retryable && cached != null) {
                publish(cached.toReadyState(stale = true))
            } else {
                publish(resumed.toState())
            }
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            publish(AuthState.SignInFailed("Email dan kata sandi wajib diisi."))
            return
        }
        publish(AuthState.Loading)
        executor.execute { publish(repository.signIn(email, password).toState()) }
    }

    fun logout() {
        executor.execute {
            repository.logout()
            publish(AuthState.SignedOut)
        }
    }

    fun close() { executor.shutdownNow() }
}

private fun MobileResult<BootstrapSnapshot>.toState(): AuthState = when (this) {
    is MobileResult.Success -> value.toReadyState(stale = false)
    is MobileResult.Failure -> when (error.code) {
        "SESSION_REQUIRED", "INVALID_ACCESS_TOKEN", "AUTHENTICATION_REQUIRED", "REFRESH_TOKEN_REUSE", "ACCOUNT_DISABLED", "AUTH_STATE_CHANGED" -> AuthState.SignedOut
        else -> AuthState.SignInFailed(error.message)
    }
}

private fun BootstrapSnapshot.toReadyState(stale: Boolean): AuthState =
    if (compatibilityStatus == "UPDATE_REQUIRED") {
        AuthState.UpdateRequired(compatibilityMessage.ifBlank { "Pembaruan aplikasi diperlukan sebelum melanjutkan." })
    } else {
        AuthState.Ready(this, stale)
    }
