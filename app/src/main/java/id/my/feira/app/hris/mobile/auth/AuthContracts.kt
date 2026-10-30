package id.my.feira.app.hris.mobile.auth

import org.json.JSONObject

data class MobileTokenPair(
    val accessToken: String,
    val refreshToken: String,
    val accessExpiresAt: String,
    val refreshIdleExpiresAt: String,
    val refreshAbsoluteExpiresAt: String,
    val deviceSessionId: String,
)

data class CapabilityState(
    val enabled: Boolean,
    val reason: String?,
    val version: Int,
)

data class BootstrapSnapshot(
    val displayName: String,
    val accountReference: String,
    val roles: List<String>,
    val compatibilityStatus: String,
    val compatibilityMessage: String,
    val capabilities: Map<String, CapabilityState>,
    val rawJson: String,
    val jobTitle: String = "",
)

data class MobileApiError(
    val code: String,
    val message: String,
    val retryable: Boolean,
    val extra: JSONObject? = null,
)

data class OnboardingPendingData(
    val email: String,
    val name: String,
    val photoComplete: Boolean,
    val passwordComplete: Boolean,
    val credentialExpiresAt: String?,
    val currentPassword: String,
)

data class SignupRequest(
    val companyCode: String,
    val inviteCode: String,
    val identifier: String,
    val loginType: String = "email",
    val password: String,
    val password2: String,
    val selfieBytes: ByteArray,
)

sealed interface MobileResult<out T> {
    data class Success<T>(val value: T) : MobileResult<T>
    data class Failure(val error: MobileApiError) : MobileResult<Nothing>
}

sealed interface AuthState {
    data object Loading : AuthState
    data object SignedOut : AuthState
    data class ConfigRequired(val message: String) : AuthState
    data class SignInFailed(val message: String) : AuthState
    data class UpdateRequired(val message: String) : AuthState
    data class OnboardingGate(val pending: OnboardingPendingData) : AuthState
    data object SelfRegister : AuthState
    data object PasswordRecovery : AuthState
    data class Ready(val bootstrap: BootstrapSnapshot, val stale: Boolean) : AuthState
}
