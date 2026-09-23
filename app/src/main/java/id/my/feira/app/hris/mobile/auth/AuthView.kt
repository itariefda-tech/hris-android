package id.my.feira.app.hris.mobile.auth

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
fun AuthRoot(
    state: AuthState,
    presenter: AuthPresenter,
) {
    // Network work is performed by AuthPresenter's executor.  Screen callbacks mutate
    // Compose state, so always return them to the Android main executor first.
    val mainExecutor = ContextCompat.getMainExecutor(LocalContext.current)
    fun onMain(onDone: (Boolean, String?) -> Unit): (Boolean, String?) -> Unit = { success, message ->
        mainExecutor.execute { onDone(success, message) }
    }

    when (state) {
        is AuthState.OnboardingGate -> {
            HrisOnboardingGateScreen(
                pending = state.pending,
                onSubmitPhoto = { currentPassword, bytes, onDone ->
                    presenter.submitOnboardingPhoto(
                        state.pending.copy(currentPassword = currentPassword),
                        bytes,
                        onMain(onDone),
                    )
                },
                onSubmitPassword = { currentPassword, p1, p2, onDone ->
                    presenter.submitOnboardingPassword(
                        state.pending.copy(currentPassword = currentPassword),
                        p1,
                        p2,
                        onMain(onDone),
                    )
                },
                onLogout = presenter::logout,
            )
        }
        is AuthState.SelfRegister -> {
            HrisRegistrationScreen(
                onSubmit = { req, onDone ->
                    presenter.submitSelfRegister(req, onMain(onDone))
                },
                onBackToLogin = presenter::backToLogin,
            )
        }
        is AuthState.PasswordRecovery -> {
            HrisPasswordRecoveryScreen(
                onRequestReset = { id, type, method, onDone ->
                    presenter.submitForgotPassword(id, type, method, onMain(onDone))
                },
                onSubmitNewPassword = { token, p1, p2, onDone ->
                    presenter.submitResetPassword(token, p1, p2, onMain(onDone))
                },
                onBackToLogin = presenter::backToLogin,
            )
        }
        else -> {
            HrisLoginScreen(
                state = state,
                onEmailLogin = presenter::signIn,
                onLogout = presenter::logout,
                onEmployeeRegistration = presenter::showSelfRegister,
                onPasswordRecovery = presenter::showPasswordRecovery,
            )
        }
    }
}

/** Backward-compatible overload */
@Composable
fun AuthRoot(state: AuthState, onLogin: (String, String) -> Unit, onLogout: () -> Unit) {
    HrisLoginScreen(
        state = state,
        onEmailLogin = onLogin,
        onLogout = onLogout,
    )
}
