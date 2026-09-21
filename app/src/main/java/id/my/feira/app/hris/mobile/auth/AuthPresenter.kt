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
        executor.execute {
            val result = repository.signIn(email, password)
            if (result is MobileResult.Failure && result.error.code == "ONBOARDING_REQUIRED") {
                val onboardingObj = result.error.extra?.optJSONObject("onboarding")
                val photoComplete = onboardingObj?.optBoolean("photo_complete", false) ?: false
                val passwordComplete = onboardingObj?.optBoolean("password_complete", false) ?: false
                val pendingName = onboardingObj?.optString("name", "Karyawan").orEmpty()
                val expiresAt = onboardingObj?.optString("credential_expires_at")
                val pending = OnboardingPendingData(
                    email = email.trim(),
                    name = pendingName.ifBlank { "Karyawan" },
                    photoComplete = photoComplete,
                    passwordComplete = passwordComplete,
                    credentialExpiresAt = expiresAt,
                    currentPassword = password,
                )
                publish(AuthState.OnboardingGate(pending))
            } else {
                publish(result.toState())
            }
        }
    }

    fun showSelfRegister() {
        publish(AuthState.SelfRegister)
    }

    fun showPasswordRecovery() {
        publish(AuthState.PasswordRecovery)
    }

    fun backToLogin() {
        publish(AuthState.SignedOut)
    }

    fun submitOnboardingPhoto(
        pending: OnboardingPendingData,
        photoBytes: ByteArray,
        onDone: (Boolean, String?) -> Unit,
    ) {
        executor.execute {
            val result = repository.submitOnboardingPhoto(pending.email, pending.currentPassword, photoBytes)
            when (result) {
                is MobileResult.Success -> {
                    val updated = pending.copy(photoComplete = true)
                    publish(AuthState.OnboardingGate(updated))
                    onDone(true, null)
                }
                is MobileResult.Failure -> onDone(false, result.error.message)
            }
        }
    }

    fun submitOnboardingPassword(
        pending: OnboardingPendingData,
        newPass: String,
        newPass2: String,
        onDone: (Boolean, String?) -> Unit,
    ) {
        executor.execute {
            val result = repository.submitOnboardingPassword(pending.email, pending.currentPassword, newPass, newPass2)
            when (result) {
                is MobileResult.Success -> {
                    publish(result.value.toReadyState(stale = false))
                    onDone(true, null)
                }
                is MobileResult.Failure -> onDone(false, result.error.message)
            }
        }
    }

    fun submitSelfRegister(
        request: SignupRequest,
        onDone: (Boolean, String?) -> Unit,
    ) {
        executor.execute {
            val result = repository.signup(request)
            when (result) {
                is MobileResult.Success -> {
                    publish(result.value.toReadyState(stale = false))
                    onDone(true, null)
                }
                is MobileResult.Failure -> onDone(false, result.error.message)
            }
        }
    }

    fun submitForgotPassword(
        identifier: String,
        loginType: String,
        method: String,
        onDone: (Boolean, String?) -> Unit,
    ) {
        executor.execute {
            val result = repository.forgotPassword(identifier, loginType, method)
            when (result) {
                is MobileResult.Success -> onDone(true, result.value)
                is MobileResult.Failure -> onDone(false, result.error.message)
            }
        }
    }

    fun submitResetPassword(
        token: String,
        newPass: String,
        newPass2: String,
        onDone: (Boolean, String?) -> Unit,
    ) {
        executor.execute {
            val result = repository.resetPassword(token, newPass, newPass2)
            when (result) {
                is MobileResult.Success -> onDone(true, result.value)
                is MobileResult.Failure -> onDone(false, result.error.message)
            }
        }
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
